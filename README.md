lib1090 [![Maven Central](https://img.shields.io/maven-central/v/de.sero-systems/lib1090.svg?label=Maven%20Central)](https://search.maven.org/search?q=g:%22de.sero-systems%22%20AND%20a:%22lib1090%22)
=========

This is a Mode S, ADS-B, TIS-B and ADS-R decoding library for Java. It was forked from the OpenSky Network's
(http://www.opensky-network.org) java-adsb library and refactored entirely to accommodate TIS-B and ADS-R.

Upgrading from v4? Version 5 changes the API in many places. See the
[migration guide from v4 to v5](MIGRATION-v4-to-v5.md).

It is based on these references:

* ICAO Aeronautical Telecommunications Annex 10 Volume IV, 6th edition (Surveillance Radar and Collision Avoidance
  Systems)
* ICAO Doc 9871 "Technical Provisions for Mode S Services and Extended Squitter" (Comm-B registers)
* EUROCAE ED-102A / RTCA DO-260B "Minimum Operational Performance Standards (MOPS) for 1090ES" (ADS-B, TIS-B and
  ADS-R version 2)
* EUROCAE ED-102B / RTCA DO-260C "Minimum Operational Performance Standards (MOPS) for 1090ES" (ADS-B, TIS-B and
  ADS-R version 3)
* RTCA DO-185B "Minimum Operational Performance Standards for TCAS II" (RA report of TCAS II version 6.04)

It supports the following Mode S downlink formats:

* DF 0: Short air-air ACAS (see ACAS below)
* DF 4: Short altitude reply
* DF 5: Short identify reply
* DF 11: All-call reply
* DF 16: Long air-air ACAS (see ACAS below)
* DF 17/18: Extended Squitter (see ADS-B, TIS-B and ADS-R formats below)
* DF 19: Military Extended Squitter (very limited)
* DF 20: Comm-B altitude reply
* DF 21: Comm-B identify reply
* DF 24: Comm-D Extended Length Message

### ADS-B

The following ADS-B formats (DF 17, and DF 18 with CF 0 or 1, and (if configured) DF 19 with AF 0) are supported, with
the transponder register that holds them where ED-102B defines one:

* TYPE 0 (BDS 0,5): Airborne position without horizontal position (if configured)
* TYPE 1-4 (BDS 0,8): Identification and category
* TYPE 5-8 (BDS 0,6): Surface position
* TYPE 9-18, 20-22 (BDS 0,5): Airborne position
* TYPE 19 (BDS 0,9): Airborne velocity
* TYPE 23, Subtype 7: Regional Mode A Broadcast (versions 0 and 1)
* TYPE 24, Subtype 1: Surface system status
* TYPE 25, Subtype 0 (BDS 6,E): High Velocity and/or Altitude, HVA position
* TYPE 25, Subtype 1 (BDS 6,F): High Velocity and/or Altitude, HVA velocity
* TYPE 26, Subtype 0 (BDS 6,8): ADS-B Wx AIREP, aircraft state
* TYPE 26, Subtype 1 (BDS 6,9): ADS-B Wx AIREP, weather state
* TYPE 26, Subtype 2 (BDS 6,A): ADS-B Wx AIREP, alternate weather state
* TYPE 27, Subtype 0 (BDS 6,B): ADS-B Wx PIREP, flight weather
* TYPE 27, Subtype 1 (BDS 6,C): ADS-B Wx PIREP, temp, wind & turbulence
* TYPE 27, Subtype 2 (BDS 6,D): ADS-B Wx PIREP, hazardous weather
* TYPE 28, Subtype 1 (BDS 6,1): Emergency/priority status
* TYPE 28, Subtype 2 (BDS 6,1): ACAS RA broadcast (see ACAS below)
* TYPE 28, Subtype 3: CAS operational coordination
* TYPE 28, Subtype 4 (BDS 6,3 and 6,4): UAS/RPAS contingency
* TYPE 29 (BDS 6,2): Target state and status
* TYPE 31 (BDS 6,5): Operational status (airborne and surface)

The formats are implemented according to EUROCAE ED-102A (ADS-B Version 2) and ED-102B (ADS-B Version 3).
The decoder properly takes care of older versions and defaults to v3 for unspecified/newer versions.

### TIS-B

The following TIS-B formats (DF 18 with CF 2, 3, 4 or 5) are supported:

* TYPE 1-4: Identification and category
* TYPE 5-8: Fine surface position
* TYPE 9-18, 20-22: Fine airborne position
* TYPE 19, Subtype 1 and 2: Velocity over ground
* CF 4: Traffic uplink management message (TIS-B and ADS-R)

With `tisbV2CompatibilityMode` (see the decoder options below), the formats that ED-102A defines and ED-102B reserves
are decoded as well: the coarse airborne position (CF 3), targets addressed by Mode A code and track file number (CF 2
with IMF 1), and airspeed and heading (TYPE 19, Subtype 3 and 4).

### ADS-R

The following ADS-R formats (DF 18 with CF 6) are supported for versions 1 to 3:

* TYPE 1-4: Identification and category
* TYPE 5-8: Surface position
* TYPE 9-18, 20-22: Airborne position
* TYPE 19: Airborne velocity (Subtype 3 and 4, airspeed and heading, in versions 1 and 2 only)
* TYPE 26, Subtype 0-2: ADS-B Wx AIREP (version 3 only)
* TYPE 28, Subtype 1: Emergency/priority status
* TYPE 29, Subtype 1: Target state and status (versions 2 and 3)
* TYPE 31: Operational status (airborne and surface)

ADS-R is decoded only once an operational status message has established the target's version; it is never decoded
as version 0.

### Comm-B

Basic support for the following Comm-B registers is implemented:

* BDS 1,0: Data link capability
* BDS 1,7: Common usage GICB capability
* BDS 2,0: Identification
* BDS 3,0: ACAS resolution advisory (see ACAS below)
* BDS 4,0: Selected vertical intention
* BDS 5,0: Track and turn report
* BDS 6,0: Heading and speed report

The decoder does not choose the register a Comm-B reply carries (see Known limitations). Once the register is chosen,
the Comm-B replies (DF 20 and 21) decode it via their `CommBReply` interface, e.g. `reply.asTrackAndTurn()`. Two aids
help with the choice: the registers that carry their code in MB bits 1-8 (BDS 1,0, 2,0 and 3,0) throw a
`BadFormatException` for a reply with another code, and BDS 4,0, 5,0 and 6,0 offer `isConsistent()`, which checks
their reserved bits and status bits. For a reply with data parity, `getAddressAssumingDataParity()` recovers the
address it modifies.

### ACAS

The content of ACAS resolution advisory messages, message bits 41-88, is decoded in `msgs.acas`, including the
threat identity (the threat's address, or its altitude, range and bearing). These layouts are supported:

* TCAS II version 6.04 (RTCA DO-185B)
* TCAS II version 7 (ICAO Annex 10 Volume IV)
* ACAS X (ICAO Annex 10 Volume IV)

An RA is not marked as version 6.04 or version 7, so the decoder can only guess which one it is (see Known limitations).

The content is available from:

* DF 16 with VDS 3,0: the coordination reply in the MV field
* BDS 3,0: the ACAS active resolution advisory report of a Comm-B reply
* TYPE 28, Subtype 2 (BDS 6,1): the ACAS RA broadcast of an extended squitter

The air-air replies, DF 0 and DF 16, also give the vertical status, the sensitivity level and the encoded reply
information, and DF 0 the cross-link capability. The data link capability report, BDS 1,0, announces the collision
avoidance system, its version and whether it is operating and generating RAs.

### Decoder options

`StatefulModeSDecoder.create()` uses the defaults below. To change any of them, use the builder:

```java
StatefulModeSDecoder<HeuristicPositionDecoder.Result> decoder = StatefulModeSDecoder.builder()
        .checkParity(false)
        .decodeBeforeVersionKnown(false)
        .build();
```

The type parameter is what the position decoder returns from `extractPosition(...)`: by default a
`HeuristicPositionDecoder.Result`, the position with the reasonableness checks it failed. It is a `PositionResult`,
so that `extractPosition(...)` can add the altitude of the message to the position decoded from it.

These position decoders come with the library:

* `HeuristicPositionDecoder`, the default, with the library's own rules: it gives a position as early as possible and
  flags it with the checks it failed, among them a speed test.
* `ED102APositionDecoder` and `ED102BPositionDecoder`, with the rules of ED-102A resp. ED-102B §2.2.10 for acquiring
  a target, validating its first position and testing each further one. The two standards differ in how a target is
  acquired: ED-102B takes its ground speed into account, and, for a receiver on the ground, decodes the first
  surface position against the receiver's position. Both decoders follow one target per address, without duplicate
  address processing. Their result, a `ReportAssemblyPositionDecoder.Result`, tells what became of a position:
  acquired, ambiguous, validated, rejected or out of range.
* `HybridPositionDecoder`, which runs two decoders side by side, each with its own state, and returns both results
  without reconciling them. `PositionDecoderSupplier.hybridPositionDecoder()` combines the library's own rules and
  those of ED-102B, e.g. to keep what both say about a position; `hybridPositionDecoder(first, second)` combines any
  two.

```java
StatefulModeSDecoder<ReportAssemblyPositionDecoder.Result> decoder = StatefulModeSDecoder.builder()
        .positionDecoderSupplier(PositionDecoderSupplier.ed102bPositionDecoder())
        .build();
```

| Option                     | Default                   | Meaning                                                                                                                                                                                                                                                                                                                                                                                                                                                                              |
|----------------------------|---------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `checkParity`              | `true`                    | Checks the parity of every extended squitter (DF=17, DF=18, and DF=19 if decoded as ADS-B) and throws a `BadFormatException` if it does not match, before the message can change the target's state. Disable it only if the input has already been checked, e.g. by the receiver: otherwise a corrupted message can change a target's ADS-B version, NIC supplements and CPR frames.                                                                                                 |
| `decodeBeforeVersionKnown` | `true`                    | The decoder learns a target's ADS-B version from its operational status message and assumes version 0 until then. Enabled, messages that version 0 does not define are decoded before the version is known, in the format of the version that defines them, as ED-102B §N.1.2 allows (e.g. target state and status, the TCAS RA broadcast). Disabled, they are decoded only once the version is known, as ED-102A §N.1.2 and ED-102B §N.2.5 NOTE 2 require. ADS-R is not affected.   |
| `decodeTypeCodeZero`       | `false`                   | Decodes ADS-B messages of TYPE Code 0 ("No Position Information") that carry a barometric altitude as airborne position messages without a valid position, so that the altitude of a target that has lost its horizontal position is not lost (ED-102B §2.2.7.1.1). A TYPE Code 0 message without altitude is never decoded further. Off by default, since an airborne position message then may come without a valid position and with an all-zero CPR encoded position.            |
| `resetSilentTargets`       | `true`                    | A target that sends no message for more than 250 seconds starts over with its next one: its ADS-B version, NIC supplements, CPR frames and altitude difference are dropped, as ED-102B §2.2.10.1.3 b requires, so that it is decoded as version 0 until its next operational status. Disabled, a target keeps its state until the cleanup removes it after an hour.                                                                                                                  |
| `tisbV2CompatibilityMode`  | `true`                    | Decodes TIS-B formats that version 2 used and ED-102B reserves: the coarse airborne position (CF=3), targets addressed by Mode A code and track file number (CF=2 with IMF=1), and the airspeed and heading velocity subtypes 3 and 4.                                                                                                                                                                                                                                               |
| `decodeDf19Adsb`           | `false`                   | Decodes DF=19 with AF=0 as ADS-B. ED-102B no longer allows it, since such a message is not guaranteed to be in the ADS-B format; enable it only for legacy data that relies on it.                                                                                                                                                                                                                                                                                                   |
| `positionDecoderSupplier`  | stateful, with speed test | The position decoder for each target, which defines what `extractPosition(...)` returns. The default, `HeuristicPositionDecoder`, decodes CPR globally and locally with its own reasonableness checks, including a speed test. `positionDecoderSupplierDefault(true)` keeps it but disables the speed test, which helps with networks of receivers whose timestamps fluctuate; `positionDecoderSupplier(...)` sets custom logic with its own return type. Both return a new builder. |

### Decoding on several threads

`StatefulModeSDecoder` is not thread-safe. It keeps state per target — the ADS-B version, NIC supplements and the CPR
frames for position decoding — and that state depends on the order in which a target's messages are decoded, so
locking alone would not make concurrent use of one instance meaningful. To decode on several threads, use one decoder
per thread and route each message to a decoder by its address. A target's messages then always reach the same decoder
in the order they were received, and the decoders share no state.

### Known limitations

**Address type of some TIS-B and ADS-R messages.** For DF=18 the target's address type is derived from the ICAO/Mode A
Flag (IMF), and the standard puts that flag at a different bit position in every message type. Some message types it
permits in ADS-R define no IMF field at all — format type code 25 is the clearest case — so their address type simply
cannot be determined. We consider this a defect in the specification rather than something a decoder can work around.

`lib1090` reports `QualifiedAddress.Type.UNKNOWN` for these. Since the decoder keys its per-target state on the
qualified address *including its type and source*, such a message neither contributes to nor reads that state. For
ADS-R, whose decoding needs the version established by an earlier operational status message, this means the message
is not decoded further and is returned as a plain `TypeCodedExtendedSquitter`.

Affected format type codes are 0, 23, 24, 25, 27 and 30. Apart from 25 these are either reserved or not decoded by this
library in any case, so 25 is the only one where the limitation costs anything today.

**TCAS II version 6.04 or version 7.** An RA report from TCAS II (BDS 3,0 or the RA broadcast) does not say whether
it comes from version 6.04 or version 7, and the two versions read it differently. The decoder takes a report as
version 6.04 if it carries none of the information that only version 7 adds, such as the threat identity. A version
7 report without it, e.g. one that reports no RA, is therefore read as version 6.04 as well. Coordination replies (DF
16) are always read as version 7.

**Type of Comm-B registers.** A Comm-B reply does not say which register it carries: that depends on the
interrogation, which a passive observer does not see. The decoder therefore does not choose the register; some
rule-based (or more sophisticated) approach has to derive it. The Comm-B section above lists the aids the library
offers.

**Formats that are not decoded.** These formats are returned without their content decoded:

* IRM interrogation and reply rate monitor (TYPE 24, Subtype 2 and 3, BDS 6,6 and 6,7)
* The payload of the traffic uplink management message (DF 18 with CF 4)
* Comm-D Extended Length Message (DF 24)
* Military Extended Squitter (DF 19), unless DF 19 with AF 0 is configured to be decoded as ADS-B

### Packaging

This is a Maven project. You can simply generate a jar file with `mvn package`.
All the output can afterwards be found in the `target` directory. There will
be two jar files

* `lib1090-VERSION.jar` contains lib1090, only.
* `lib1090-VERSION-fat.jar` includes lib1090 and all its dependencies.

#### Maven Central

We have also published this project on Maven Central. Just include the following dependency in your project:

```
<dependency>
  <groupId>de.sero-systems</groupId>
  <artifactId>lib1090</artifactId>
  <version>VERSION</version>
</dependency>
```

Get the latest version number [here](https://search.maven.org/artifact/de.sero-systems/lib1090).
