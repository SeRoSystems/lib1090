Migrating from lib1090 v4 to v5
===============================

Version 5 restructures the message classes and adds ADS-B version 3, with the matching updates to ADS-R and TIS-B.
Most code written against v4 will not compile without changes. This guide covers the changes that most users run
into, in the order in which they typically show up. The [CHANGELOG](CHANGELOG.md) lists every breaking change; the
[example decoder](src/main/java/de/serosystems/example/ExampleDecoder.java) shows the v5 API in use.

lib1090 v5 still targets Java 8, and its Maven coordinates are unchanged:

```
<dependency>
  <groupId>de.sero-systems</groupId>
  <artifactId>lib1090</artifactId>
  <version>5.0.0</version>
</dependency>
```

### Creating the decoder

The constructors of `StatefulModeSDecoder` are gone. Use `StatefulModeSDecoder.create()` for the defaults, or the
builder for anything else:

| v4                                                   | v5                                                                                    |
|------------------------------------------------------|---------------------------------------------------------------------------------------|
| `new StatefulModeSDecoder()`                         | `StatefulModeSDecoder.create()`                                                       |
| `new StatefulModeSDecoder(true)` (no speed test)     | `StatefulModeSDecoder.builder().positionDecoderSupplierDefault(true).build()`         |
| `new StatefulModeSDecoder(supplier)`                 | `StatefulModeSDecoder.builder().positionDecoderSupplier(supplier).build()`            |
| `PositionDecoderSupplier.statefulPositionDecoder()`  | `PositionDecoderSupplier.heuristicPositionDecoder()`                                  |
| `StatefulPositionDecoder`                            | `HeuristicPositionDecoder`                                                            |

The decoder now has a type parameter: what its position decoder returns from `extractPosition(...)` (see
Positions below). With the default position decoder, that is a `HeuristicPositionDecoder.Result`:

```java
StatefulModeSDecoder<HeuristicPositionDecoder.Result> decoder = StatefulModeSDecoder.create();
```

`positionDecoderSupplier(...)` and `positionDecoderSupplierDefault(...)` return a *new* builder of the position
decoder's type, so keep chaining on their result rather than on the builder you called them on.

A custom position decoder needs adapting as well: `PositionDecoder<P>` and `PositionDecoderSupplier<P>` now carry
the type of what `decodePosition(...)` returns, a `PositionResult`, where v4 returned a `Position`. `Position`
implements `PositionResult`, so a decoder that keeps returning positions becomes a `PositionDecoder<Position>`.

The builder also exposes options that v4 did not have, and some of them change the default behaviour. See
[Behaviour that changed silently](#behaviour-that-changed-silently) below and the decoder options in the
[README](README.md#decoder-options).

### Timestamps

Every `decode(...)` method takes a mandatory `java.time.Instant` instead of a `long` in milliseconds:

```java
// v4
decoder.decode(raw, timestampMillis);
// v5
decoder.decode(raw, Instant.ofEpochMilli(timestampMillis));
```

The same goes for code that builds messages or a `CPREncodedPosition` itself: their constructors take a non-null
`Instant`, where v4 took a nullable `Long` and skipped the time-based CPR checks for `null`.

`decode(ModeSDownlinkMsg, Instant)` no longer declares `UnspecifiedFormatError`. A `catch` of that exception around
this overload alone no longer compiles, so remove it there. The overloads taking a raw message still declare it.

### Telling messages apart

v4 identified a message by `getType()`, which returned a `ModeSDownlinkMsg.subtype` constant, and modelled the ADS-B
versions as an inheritance chain, e.g. `AirbornePositionV2Msg extends AirbornePositionV1Msg`. Both are gone. In v5,
the versions of a message are sibling classes, and what they share is an interface in the new package
`msgs.squitter`. Use `instanceof` on the interface for what all versions have, and on the class for what only one
version has. The interfaces match ADS-R and TIS-B messages as well, which the v4 `ADSB_…` constants did not; add
`msg instanceof ADSBMsg` to keep to direct ADS-B:

```java
// v4
switch (msg.getType()) {
    case ADSB_AIRBORN_POSITION_V0:
    case ADSB_AIRBORN_POSITION_V1:
    case ADSB_AIRBORN_POSITION_V2:
        AirbornePositionV0Msg ap = (AirbornePositionV0Msg) msg;
        // ...
        if (msg.getType() == ModeSDownlinkMsg.subtype.ADSB_AIRBORN_POSITION_V2)
            System.out.println(((AirbornePositionV2Msg) msg).hasNICSupplementB());
        break;
    // ...
}

// v5
if (msg instanceof AirbornePositionMsg) {      // msgs.squitter, any version, ADS-B, ADS-R and fine TIS-B
    AirbornePositionMsg ap = (AirbornePositionMsg) msg;
    // ...
    if (msg instanceof AirbornePositionV2Msg)  // msgs.adsb, version 2 only
        System.out.println(((AirbornePositionV2Msg) msg).getNICSupplementB());
}
```

Code that relies on a newer version being an instance of an older one, e.g. `instanceof AirbornePositionV1Msg` to
catch versions 1 and 2, now only matches that one version. Test for the interface instead.

Several v4 classes in `msgs.adsb` and `msgs.adsr` are now interfaces in `msgs.squitter`, with a class per version
in `msgs.adsb` and `msgs.adsr`: `AirspeedHeadingMsg`, `EmergencyOrPriorityStatusMsg`, `IdentificationMsg`,
`TargetStateAndStatusMsg` and `VelocityOverGroundMsg`. Not every version has every class: version 3 replaces the
velocity messages with `AirborneVelocityV3Msg`, and target state and status starts with version 1. `PositionMsg`
moved from `msgs` to `msgs.squitter`. For most code, adding `import de.serosystems.lib1090.msgs.squitter.*;` is the
first step. Beware that `msgs.tisb` still has classes named `AirspeedHeadingMsg`, `IdentificationMsg` and
`VelocityOverGroundMsg`, and an interface `AirborneVelocityMsg`, so importing both packages with `*` makes these names
ambiguous.

ADS-R is not defined for version 0, and v5 does not decode it: the v4 classes `adsr.AirbornePositionV0Msg`,
`adsr.SurfacePositionV0Msg` and `adsr.OperationalStatusV0Msg` are gone.

Further changes to how messages are told apart:

* The marker interfaces `ADSBMsg`, `ADSRMsg` and `TISBMsg` tell by which path a message was received.
* `ExtendedSquitter` is only the DF 17-19 envelope. A message with a format type code that the decoder does not
  decode further is returned as a `TypeCodedExtendedSquitter`, which also holds `getFormatTypeCode()`.
* The static helpers `StatefulModeSDecoder.isPosition(...)`, `isAirbornePosition(...)` and `isSurfacePosition(...)`
  are gone. Test for `PositionMsg`, `AirbornePositionMsg` or `SurfacePositionMsg` instead.
* The TIS-B coarse position, `tisb.CoarsePositionMsg`, has no format type code and is only a `PositionMsg`, not an
  `AirbornePositionMsg`.
* Renamed classes: `TCASResolutionAdvisoryMsg` → `ACASResolutionAdvisoryMsg`, `MLATSystemStatusMsg` →
  `SurfaceSystemStatusMsg`.

### Parity check

v4 left the parity check to the caller. The v4 example did this:

```java
if (msg.getParity() == 0 || msg.checkParity()) { ... }
```

v5 checks the parity of every extended squitter (DF 17, DF 18, and DF 19 if decoded as ADS-B) and throws a
`BadFormatException` if it fails, before the message can change the target's state. Remove your own check for these
formats. If your input has already been checked, e.g. by the receiver, disable it with
`builder().checkParity(false)`.

If your receiver removes the CRC from the parity field, leaving 0 in an intact message, say so with `crcRemoved`:
`decoder.decode(raw, true, timestamp)`. The parameter was called `noCRC` in v4. `ModeSDownlinkMsg.checkParity()` and
`equals()` now respect it, so messages from such a receiver must be built with `crcRemoved = true` to pass the check
and to compare equal to the same message received with its CRC intact.

### Positions

`extractPosition(...)` no longer returns a `Position` carrying a reasonable flag. It returns what the position
decoder defines, by default a `HeuristicPositionDecoder.Result` with the position and the reasonableness checks it
failed:

```java
// v4
Position p = decoder.extractPosition(msg.getAddress(), ap, receiver);
if (p != null && p.isReasonable()) { ... }

// v5
HeuristicPositionDecoder.Result r = decoder.extractPosition(msg.getAddress(), ap, receiver);
if (r != null && r.isReasonable()) {
    Position p = r.getPosition();
    // ...
}
```

`r.getFailedChecks()` tells which checks a position failed.

`Position.isReasonable()` and `setReasonable()` are gone, and so is `CPREncodedPosition.decodePosition(...)`. Its
checks belong to the decoder now; `decodeGlobal(...)` and `decodeLocal(...)` decode without them. They also replace
`cpr.CompactPositionReporting` and its `decodeGlobalPosition(...)` and `decodeLocalPosition(...)`, which are gone. A
local decode that comes out with a latitude beyond the poles returns `null`, where v4 returned the position as not
reasonable.

v5 also offers position decoders with the rules of ED-102A and ED-102B, and one that runs two side by side. See
[Decoder options](README.md#decoder-options).

### Addresses and per-target state

`QualifiedAddress` is no longer nested in `ModeSDownlinkMsg`; import `de.serosystems.lib1090.msgs.QualifiedAddress`.
It now carries a `QualifiedAddress.Source` (transponder, non-transponder, TIS-B or ADS-R), which takes part in
`equals` and `hashCode`, and its constructors take the source as a third argument.

The same aircraft received via DF 17 and via ADS-R thus yields two unequal addresses. If you key your own per-target
data on `QualifiedAddress`, you will see them as separate targets, as ED-102B requires for reports. To merge them,
key on `getAddress()` and `getType()` only. The decoder keeps its own state apart by source as well: in v4, an ADS-R
operational status could set the version used for direct ADS-B, for example.

The `QualifiedAddress` constructors reject an address that does not fit in 24 bits with an
`IllegalArgumentException`.

DF 19 is no longer decoded as ADS-B by default, and `ModeSDownlinkMsg.getAddress()` types its address `RESERVED`
for every AF. To decode DF 19 with AF 0 as ADS-B, as v4 did, use `builder().decodeDf19Adsb(true)`; the messages
decoded this way carry an `ICAO24` address, as in v4. `ModeSDownlinkMsg.assumingAdsbAddress()` gives that reading
for a single reply.

### Operational status messages

The capability class (CC) and operational mode (OM) fields begin with a format selector that decides the layout of
the rest of the field, and ADS-B version 3 uses more than one layout. Their subfields are therefore no longer
accessors of the message. `getCapabilityClass()` and `getOperationalMode()` return an object, which you test with
`instanceof` for the interface that carries the subfield you want:

```java
// v4
System.out.println(opstat.hasOperationalTCAS());

// v5
CapabilityClassCode cc = opstat.getCapabilityClass();
if (cc instanceof AirborneCapabilityClassCode)
    System.out.println(((AirborneCapabilityClassCode) cc).isCollisionAvoidanceOperational());
```

The raw fields are available as `getCapabilityClassCodeEncoded()` and `getOperationalModeCodeEncoded()`. The version
is `getMOPSVersion()`, which was `getVersion()` in v4.

v4 threw a `BadFormatException` for an operational status of version 1 or 2 whose capability class had a format
selector other than 0. v5 decodes the message and reports the field as `UnknownCapabilityClassCode`, and likewise an
operational mode with an unknown selector as `UnknownOperationalModeCode`; v4 did not check that selector. For
version 1, the selector includes ME bits 13–14, so a version 1 capability class with these bits set, which v4 read
normally, is now unknown.

The accessors are renamed so that the prefix says what the value asserts. The most common ones, with the type that
declares the v5 accessor:

| v4                              | v5                                                | declared by                                       |
|---------------------------------|---------------------------------------------------|---------------------------------------------------|
| `hasOperationalTCAS()`          | `isCollisionAvoidanceOperational()`               | `AirborneCapabilityClassCode`                     |
| `hasTCASResolutionAdvisory()`   | `isCollisionAvoidanceResolutionAdvisoryActive()`  | `KnownOperationalModeCode`                        |
| `hasActiveIDENTSwitch()`        | `isIDENTSwitchActive()`                           | `KnownOperationalModeCode`                        |
| `hasAirReferencedVelocity()`    | `supportsARVReport()`                             | `AirborneCapabilityClassCodeV1V2`                 |
| `hasTargetStateReport()`        | `supportsTSReport()`                              | `AirborneCapabilityClassCodeV1V2`                 |
| `hasLowTxPower()`               | `isB2Low()`                                       | `SurfaceCapabilityClassCode`                      |
| `getHorizontalReferenceDirection()` | `isHeadingReferencedToMagneticNorth()`        | the message, except airborne version 3            |
| `getAirplaneLength()`, `getAirplaneWidth()` | `getAircraftVehicleSize().getLength()`, `.getWidth()` | the surface message                 |

Version 3 capability classes have no `supportsARVReport()` or `supportsTSReport()`. The length and width are each an
`Extent` rather than a number with `-1` for unknown: at most a value, more than a value, or unknown.

For version 1, `isCollisionAvoidanceOperational()` does not mean what v4's `hasOperationalTCAS()` returned. See
[Behaviour that changed silently](#behaviour-that-changed-silently).

### Quality indicators

NIC, NACp, NACv, SIL, GVA and SDA are reached two ways. `get…Encoded()` returns the category as the standard's
table numbers it, and an accessor named for the quantity returns a type from `decoding.quality` that tells what the
category guarantees:

| v4                                          | v5, category          | v5, quantity                          |
|---------------------------------------------|-----------------------|---------------------------------------|
| `getNIC()`                                  | `getNICEncoded()`     | `getContainmentRadius()`              |
| `getNACp()`, `getPositionUncertainty()`     | `getNACpEncoded()`    | `getEstimatedPositionUncertainty()`   |
| `getNACv()`, `getAccuracyBound()`           | `getNACvEncoded()`    | `getHorizontalVelocityError()`        |
| `getSIL()`                                  | `getSILEncoded()`     | `getSourceIntegrityLevel()`           |
| `getGVA()`, `getGeometricVerticalAccuracy()` | `getGVAEncoded()`    | `getGeometricVerticalAccuracy()`      |
| `getSystemDesignAssurance()`                | `getSDAEncoded()`     | `getSystemDesignAssurance()`          |

Some of these moved or changed their meaning:

* v4's `getSystemDesignAssurance()` returned the category. The v5 method of that name returns the quantity, and both
  SDA accessors are on the operational mode, `opstat.getOperationalMode()`, not on the message.
* v4's `getNACv()` of the airspeed and heading messages returned a velocity error in m/s, not the category; its v5
  counterpart is `getHorizontalVelocityError()`.
* The NACv of the surface capability class is reached through `opstat.getCapabilityClass()`, and has only
  `getHorizontalVelocityError()`.

The v4 translations returned `-1` for categories the standards distinguish. The v5 types answer
`getGuaranteedUpperBound()` with `NaN` where nothing is guaranteed, so a check like
`getGuaranteedUpperBound() < limit` fails for an unknown quality. A containment radius that the standard bounds only
from below gives `POSITIVE_INFINITY` instead, so test with `< limit` rather than `Double.isNaN(...)`.
`getHorizontalContainmentRadiusLimit()` follows the same rule.

The NIC and SIL supplements are values, not predicates: `hasNICSupplementA()` → `getNICSupplementA()` (likewise B
and C), `hasSILSupplement()` → `getSILSupplement()`. This applies to the messages that transmit a supplement: the
operational status messages, the TIS-B velocity messages and, for supplement B, the airborne position messages.
`getNICSupplementC()` is on the surface capability class, `opstat.getCapabilityClass()`.

The position messages no longer have the supplements A and C that v4 had the decoder set on them, nor
`setNICSupplementA()` and `setNICSupplementC()`. Instead, the decoder returns a `…PositionMsg.WithNICSupplements`,
which answers `getNICEncoded()` and `getContainmentRadius()` from the supplements it knew. For any other set of
supplements, `getNavigationCharacteristics(NICSupplements)` gives the row; a position message built outside the
decoder assumes none are known. A supplement that is not known is no longer reported as clear.

TIS-B position messages read their integrity from ED-102B TABLE N-16, which defines no NACp and no SIL, so
`getNACp()`, `getPositionUncertainty()` and `getSIL()` are gone from `FineAirbornePositionMsg` and
`FineSurfacePositionMsg`.

### Other renamed accessors

The `Info` suffix is dropped from the availability accessors, and raw values get the suffix `Encoded`. A selection:

| v4                                              | v5                                                      |
|-------------------------------------------------|---------------------------------------------------------|
| `hasVelocityInfo()`, `hasVerticalRateInfo()`    | `hasVelocity()`, `hasVerticalRate()`                    |
| `hasAirspeedInfo()`, `hasHeadingStatusFlag()`   | `hasAirspeed()`, `hasHeading()`                         |
| `hasSelectedAltitudeInfo()`, `hasSelectedHeadingInfo()`, `hasModeInfo()` | `hasSelectedAltitude()`, `hasSelectedHeading()`, `hasMode()` |
| `hasBarometricPressureSettingInfo()`            | `hasBarometricPressureSetting()`                        |
| `hasTrackHeadingInfo()`                         | `hasTrackHeading()`                                     |
| `hasGeoMinusBaroInfo()`                         | `hasDiffBaroAlt()`                                      |
| `getGeoMinusBaro()` (`Integer`)                 | `getDiffBaroAlt()` (`DiffBaroAlt`), also on the decoder |
| `getEastToWestVelocity()`, `getNorthToSouthVelocity()` | `getWestToEastVelocity()`, `getSouthToNorthVelocity()`, with the opposite sign |
| `getHeading()` of ADS-R and TIS-B velocity over ground | `getTrueTrackAngle()`, as for ADS-B              |
| `isMagneticHeading()` of TIS-B airspeed and heading | `isHeadingReferencedToMagneticNorth()`              |
| `IdentificationMsg.getIdentity()`               | `getIdentification()`                                   |
| `IdentificationMsg.getEmitterCategory()`        | `getEmitterCategoryEncoded()`                           |
| `IdentificationMsg.getCategoryDescription()`    | `getEmitterCategory()`                                  |
| `getEmergencyStateCode()`                       | `getEmergencyStateEncoded()`                            |
| `getEmergencyStateText()`                       | `getEmergencyState().getText()`, or `getReportedEmergencyState()` to compare across versions |
| `getGroundSpeed()`, `getGroundSpeedResolution()` of surface positions | `getMovement().getGroundSpeed()`, an `Interval` |
| `getAltitudeCode()`, `getIdentityCode()` of Mode S replies | `getAltitudeEncoded()`, `getIdentityEncoded()` |

Watch out for `IdentificationMsg.getEmitterCategory()`: the name exists in both versions, but returns the description
in v5. It returns a `String` instead of a `byte`, so the compiler catches numeric uses, but not string concatenation,
printing or logging.

### ACAS, Comm-B and Mode S replies

* The content of ACAS resolution advisories is decoded in the new package `msgs.acas`, one class per layout, since
  ACAS X uses another one than TCAS. `ACASActiveResolutionAdvisoryReport` (BDS 3,0) and `ACASResolutionAdvisoryMsg`
  return a `ResolutionAdvisory` from `getResolutionAdvisory()`, and `LongACAS` a `ResolutionAdvisoryState`; each
  returns `null` where the message defines no layout. Their own field accessors, such as `getActiveRA()`,
  `getRACRecord()` and `noPassBelow()`, are gone, and `isTCAS6()` is `instanceof TCAS6ResolutionAdvisory`.
* `ThreatIdentityData` moved to `msgs.acas`. Its `getBearing()` returns the middle of the bearing step as a `Float`,
  where v4 returned a `Float[]` with the lower and upper end; `getBearingInterval()` gives the step. For its range,
  see [Behaviour that changed silently](#behaviour-that-changed-silently).
* `hasOperatingACAS()` of `ShortACAS` and `LongACAS` returns `Boolean`, `null` where the reply information does not
  tell (RI 5-15). `if (reply.hasOperatingACAS())` still compiles, but throws a `NullPointerException` for these
  replies. `getReplyInformation()` is now `getReplyInformationEncoded()`.
* BDS registers are told apart with `instanceof`. `BDSRegister.bdsCode`, `getBds()`, `setBds()` and
  `extractBdsCode()` are gone; the new `getBDSCode()` returns a `BDSCode`. `DataLinkCapabilityReport` is abstract:
  use `DataLinkCapabilityReport.decode()`, which, like the `AircraftIdentification` constructor, throws a
  `BadFormatException` for a message that holds another register. Its ACAS accessors are renamed as well, e.g.
  `getTcasVersionNumber()` → `getACASVersionNumber()` (see the CHANGELOG). To decode the register of a Comm-B reply,
  use its `CommBReply` interface, e.g. `reply.asHeadingAndSpeed()`.
* `ModeSDownlinkMsg.CRC_polynomial`, a `byte[]`, is removed; use the `int` `CRC_POLYNOMIAL`, `0xfff409`.

### Behaviour that changed silently

Once your code compiles against v5, these calls keep their names and return types, but give different results.
Check your code for each of them:

* **Barometric pressure setting.** `getBarometricPressureSetting()` of target state and status messages returns the
  setting itself, 800 to 1208 mb. v4 returned the setting minus 800 mb, so code that adds 800 itself now gets a
  wrong value; drop the addition. `getBarometricPressureSettingEncoded()` gives the raw code n, which stands for
  (n − 1) × 0.8 mb above 800 mb, 0 meaning none.
* **Threat range.** `ThreatIdentityData.getRange()` returns (n − 1)/10 NM for code n from 2 to 126. v4 divided in
  integer arithmetic and returned ⌊(n − 1)/10⌋ − 0.05 NM, e.g. −0.05 NM for codes 2 to 10. Codes 1 and 127, which
  v4 reported as 0.05 and 11.95 NM, give `null`, and so does a threat identified by its address, for which v4 threw
  a `NullPointerException`. `getRangeInterval()` gives the step.
* **Collision avoidance operational, version 1.** In version 1, the bit v4's `hasOperationalTCAS()` returned means
  "Not-TCAS". `isCollisionAvoidanceOperational()` inverts it, so for version 1 targets it returns the opposite of
  what v4 returned. Versions 0 and 2 are unchanged.
* **Parity check.** The decoder rejects extended squitters that fail the parity check (see above).
* **Target state and status before the version is known.** Subtype 1 is decoded as version 3, as ED-102B §N.1.2
  prescribes; v4 decoded it as version 2, and dropped it when ME bit 11 was set, which v5 reads as part of the
  selected altitude. `builder().decodeBeforeVersionKnown(false)` decodes it only once the version is known, which is
  not what v4 did either. The option also covers subtype 0, the TCAS RA broadcast and the message types version 3
  introduced; see its javadoc.
* **Messages that depend on the version.** For a target known to be version 1, the TCAS RA broadcast (TYPE Code 28
  subtype 2) and target state and status subtype 1 are no longer decoded, as version 1 does not define them, and
  subtype 0 is decoded as `TargetStateAndStatusV1Msg`, where v4 returned a plain `ExtendedSquitter`. The decoder
  takes the version only from operational status subtype 0, and from subtype 1 with a version other than 0; v4 took
  it from any TYPE Code 31 message.
* **Silent targets.** A target that sends no message for more than 250 seconds starts over with its next one, all
  its state dropped: its ADS-B version, NIC supplements, CPR frames, position reference and difference from
  barometric altitude. This applies per `QualifiedAddress`, to ADS-R and TIS-B as well.
  `builder().resetSilentTargets(false)` keeps the state until the cleanup that drops targets silent for an hour,
  which v5 runs every million messages and v4 only when it tracked more than 30,000 targets.
* **DF 19.** Not decoded as ADS-B by default (see above).
* **Separate targets per source.** `QualifiedAddress` includes the source (see above).
* **Track angle.** `getTrueTrackAngle()` of velocity over ground messages returns `null` for a target that is not
  moving, where v4 returned 0°.
* **Altitude codes.** Gillham codes that the ICAO Annex 10 table does not contain decode to `null` instead of an
  altitude.

### Serialization

The `serialVersionUID`s of the message classes changed, so objects serialized with v4 cannot be read with v5. In
practice, serializing a message did not work in v4 anyway; it does in v5.
