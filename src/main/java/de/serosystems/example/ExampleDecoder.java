/*
 *  This file is part of lib1090.
 *  Copyright (C) 2026 SeRo Systems GmbH
 *
 *  lib1090 is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  (at your option) any later version.
 *
 *  lib1090 is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with de.serosystems.lib1090.  If not, see <http://www.gnu.org/licenses/>.
 */

package de.serosystems.example;

import de.serosystems.lib1090.Position;
import de.serosystems.lib1090.StatefulModeSDecoder;
import de.serosystems.lib1090.Tools;
import de.serosystems.lib1090.cpr.HeuristicPositionDecoder;
import de.serosystems.lib1090.decoding.diffbaroalt.DiffBaroAlt;
import de.serosystems.lib1090.decoding.pirep.Layer;
import de.serosystems.lib1090.decoding.quality.SystemDesignAssurance;
import de.serosystems.lib1090.exceptions.BadFormatException;
import de.serosystems.lib1090.exceptions.UnspecifiedFormatError;
import de.serosystems.lib1090.msgs.ModeSDownlinkMsg;
import de.serosystems.lib1090.msgs.acas.ResolutionAdvisory;
import de.serosystems.lib1090.msgs.acas.ResolutionAdvisoryReport;
import de.serosystems.lib1090.msgs.acas.ResolutionAdvisoryState;
import de.serosystems.lib1090.msgs.acas.ThreatIdentityData;
import de.serosystems.lib1090.msgs.adsb.*;
import de.serosystems.lib1090.msgs.modes.*;
import de.serosystems.lib1090.msgs.squitter.*;

import java.time.Instant;
import java.util.Scanner;

/**
 * ADS-B decoder example: It reads STDIN line-by-line. It should be fed with
 * comma-separated timestamp, receiver latitude, receiver longitude and the
 * raw Mode S/ADS-B message. Receiver coordinates can be omitted. In that
 * case, surface position messages cannot be decoded properly and plausibility
 * checks for positions are limited.
 * <p>
 * Example input:
 * <p>
 * 1,8d4b19f39911088090641010b9b0
 * 2,8d4ca513587153a8184a2fb5adeb
 * 3,8d3413c399014e23c80f947ce87c
 * 4,5d4ca88c079afe
 * 5,a0001838ca3e51f0a80000ef614d
 * 6,8d47a36a58c38668ffb55f000000
 * 7,5d506c28387c97
 * 8,a8000102fe81c100000000085acf
 * 9,a0001839000000000000007988fd
 * <p>
 * Line 6 is an extended squitter from a receiver that removes the CRC, leaving 0 in the parity field.
 */
public class ExampleDecoder {
    // The ModeSDecoder does all the magic for us
    // its type parameter is what the position decoder returns: by default, a position with the reasonableness
    // checks it failed
    private final StatefulModeSDecoder<HeuristicPositionDecoder.Result> decoder = StatefulModeSDecoder.create();

    /**
     *
     * @param timestamp time of applicability (or reception) of the message
     * @param raw       Mode S messages as hex string
     * @param receiver  the location of the receiver for sanity checks on decoded positions (optional)
     */
    public void decodeMsg(Instant timestamp, String raw, Position receiver) {
        ModeSDownlinkMsg msg;
        try {
            ModeSDownlinkMsg reply = new ModeSDownlinkMsg(raw);
            // some receivers deliver the parity field with the CRC already removed, which leaves 0 in an intact
            // extended squitter; a message whose CRC comes out as 0 by chance is unlikely (2^-24); for the other
            // formats, whose parity field carries the address or the interrogator code, this cannot be told from the
            // message, so a stream of such a receiver should rather be decoded with crcRemoved throughout:
            // decoder.decode(raw, true, timestamp)
            boolean extendedSquitter = reply.getDownlinkFormat() == 17 || reply.getDownlinkFormat() == 18;
            if (extendedSquitter && reply.getParity() == 0)
                reply = new ModeSDownlinkMsg(raw, true);
            msg = decoder.decode(reply, timestamp);
        } catch (BadFormatException e) {
            System.out.println("Malformed message! Skipping it. Message: " + e.getMessage());
            return;
        } catch (UnspecifiedFormatError e) {
            // raised while reading the raw message for DF=18 with CF=7, which ED-102B §2.2.3.2.1.3
            // TABLE 2-7 reserves; the decoder returns every other unknown format as an undecoded message
            System.out.println("Unspecified message! Skipping it...");
            return;
        }

        String icao24 = msg.getAddress().getHexAddress();

        // now check the message type; extended squitters that fail the parity check have already been
        // rejected by the decoder
        if (msg instanceof AirbornePositionMsg) {
            AirbornePositionMsg ap = (AirbornePositionMsg) msg;
            System.out.print("[" + icao24 + "]: ");

            // use CPR to decode position
            // CPR needs at least 2 positions or a reference, otherwise we get null here
            HeuristicPositionDecoder.Result c0 = decoder.extractPosition(msg.getAddress(), ap, receiver);
            if (c0 == null)
                System.out.println("Cannot decode position yet.");
            else {
                // latitude and longitude are decoded from the CPR encoded position; the altitude is that of the
                // message, which is printed below
                Position p0 = c0.getPosition();
                System.out.println("Now at position (" + p0.getLatitude() + "," + p0.getLongitude() + ")");
                // some transponders broadcast false positions, and a decode can come out wrong: check before use
                if (!c0.isReasonable())
                    System.out.println("          Position failed reasonableness checks: " + c0.getFailedChecks());
            }
            System.out.println("          Horizontal containment radius limit/protection level: " +
                    ap.getContainmentRadius() + " (" + ap.getHorizontalContainmentRadiusLimit() + " m)");

            if (ap.hasValidAltitude()) {
                System.out.println("          Altitude: " + ap.getAltitude() + " ft");
                System.out.println("          Altitude Reference System: " + ap.getAltitudeType());
            }

            DiffBaroAlt geoMinusBaro = decoder.getDiffBaroAlt(msg);
            if (ap.hasValidAltitude() && ap.getAltitudeType() == Position.AltitudeType.BAROMETRIC_ALTITUDE && geoMinusBaro != null) {
                System.out.println("          Height (geom.): " + (ap.getAltitude() + geoMinusBaro.getValue()) + " ft");
            }

            System.out.println("          Navigation Integrity Category: " + ap.getNICEncoded());
            System.out.println("          Surveillance status: " + ap.getSurveillanceStatusDescription());

            // we want to inspect fields for ADS-B of different versions
            if (msg instanceof AirbornePositionV0Msg) {
                AirbornePositionV0Msg ap0 = (AirbornePositionV0Msg) msg;
                // NACp and SIL for newer ADS-B versions contained in operational status message
                byte nacP = ap0.getNACpEncoded();
                System.out.println("          Navigation Accuracy Category for position (NACp): " + nacP);
                System.out.println("          Position Uncertainty (based on NACp): " + ap0.getEstimatedPositionUncertainty());
                System.out.println("          Surveillance Integrity Level (SIL): " + ap0.getSourceIntegrityLevel());
            } else if (msg instanceof AirbornePositionV2Msg) {
                AirbornePositionV2Msg ap2 = (AirbornePositionV2Msg) msg;
                System.out.println("          NIC supplement B set: " + ap2.getNICSupplementB());
            } else if (msg instanceof AirbornePositionV3Msg) {
                AirbornePositionV3Msg ap3 = (AirbornePositionV3Msg) msg;
                System.out.println("          NIC supplement B set: " + ap3.getNICSupplementB());
            }
        } else if (msg instanceof SurfacePositionMsg) {
            SurfacePositionMsg surfacePosition = (SurfacePositionMsg) msg;
            System.out.print("[" + icao24 + "]: ");

            HeuristicPositionDecoder.Result sPos0 = decoder.extractPosition(msg.getAddress(), surfacePosition, receiver);
            // decode the position if possible; prior position needed
            if (sPos0 == null)
                System.out.println("Cannot decode position yet or no reference available (yet).");
            else {
                Position p0 = sPos0.getPosition();
                System.out.println("Now at position (" + p0.getLatitude() + "," + p0.getLongitude() + ")");
                if (!sPos0.isReasonable())
                    System.out.println("          Position failed reasonableness checks: " + sPos0.getFailedChecks());
            }

            if (surfacePosition.hasValidHeading())
                System.out.println("          Heading: " + surfacePosition.getHeading() + "°");
            System.out.println("          Airplane is on the ground.");

            if (surfacePosition.hasGroundSpeed()) {
                System.out.println("          Ground speed: " + surfacePosition.getMovement().getGroundSpeed());
            }

            System.out.println("          Horizontal containment radius limit/protection level: " +
                    surfacePosition.getContainmentRadius() + " ("
                    + surfacePosition.getHorizontalContainmentRadiusLimit() + " m)");
            System.out.println("          Navigation Integrity Category: " + surfacePosition.getNICEncoded());

            // we want to inspect fields for ADS-B of different versions
            if (msg instanceof SurfacePositionV0Msg) {
                SurfacePositionV0Msg sp0 = (SurfacePositionV0Msg) msg;
                // NACp and SIL for newer ADS-B versions contained in operational status message
                // Use the following only with version 0 as the others are more accurate
                byte nacP = sp0.getNACpEncoded();
                System.out.println("          Navigation Accuracy Category for position (NACp): " + nacP);
                System.out.println("          Position Uncertainty (based on NACp): " + sp0.getEstimatedPositionUncertainty());
                System.out.println("          Surveillance Integrity Level (SIL): " + sp0.getSourceIntegrityLevel());
            }
        } else if (msg instanceof EmergencyOrPriorityStatusMsg) {
            EmergencyOrPriorityStatusMsg status = (EmergencyOrPriorityStatusMsg) msg;
            System.out.println("[" + icao24 + "]: " + status.getReportedEmergencyState().getText());
            if (status instanceof ModeACodeMsg) {
                System.out.println("          Mode A code is " + ((ModeACodeMsg) status).getIdentity());
            }
        } else if (msg instanceof RegionalModeABroadcastMsg) {
            RegionalModeABroadcastMsg modeACode = (RegionalModeABroadcastMsg) msg;
            System.out.println("[" + icao24 + "]: Mode A code is " + modeACode.getIdentity());
        } else if (msg instanceof AirspeedHeadingMsg) {
            AirspeedHeadingMsg airspeed = (AirspeedHeadingMsg) msg;
            System.out.println("[" + icao24 + "]: Airspeed: " +
                    (airspeed.hasAirspeed() ? airspeed.getAirspeed() + " kt" : "unknown"));

            // the heading status bit tells whether a heading is available, in every version
            if (!airspeed.hasHeading()) {
                System.out.println("          Heading: unknown");
            } else if (decoder.getAdsbVersion(msg) == 0) {
                // version 0 always reports the heading relative to magnetic north, ED-102B §N.2.3.11 TABLE N-11 NOTE 3
                System.out.println("          Heading: " + airspeed.getHeading() + "° relative to magnetic north");
            } else {
                // from version 1 on, the aircraft operational status message tells the reference direction
                System.out.println("          Heading: " + airspeed.getHeading() + "°");
            }

            if (airspeed.hasVerticalRate())
                System.out.println("          Vertical rate: " +
                        (airspeed.hasVerticalRate() ? airspeed.getVerticalRate() + " ft/min" : "unknown"));
        } else if (msg instanceof IdentificationMsg) {
            IdentificationMsg ident = (IdentificationMsg) msg;
            System.out.println("[" + icao24 + "]: Callsign: " + new String(ident.getIdentification()));
            System.out.println("          Category: " + ident.getEmitterCategory());
        } else if (msg instanceof OperationalStatusMsg) {
            OperationalStatusMsg opstat = (OperationalStatusMsg) msg;
            System.out.println("[" + icao24 + "]: Using ADS-B version " + opstat.getMOPSVersion());

            // Subfields outside the capability class and operational mode fields sit on the message
            // itself, since their position does not depend on any format selector.
            if (msg instanceof AirborneOperationalStatusMsg) {
                AirborneOperationalStatusMsg opstatA = (AirborneOperationalStatusMsg) msg;
                System.out.println("          Navigation Accuracy Category for position (NACp): " + opstatA.getNACpEncoded());
                System.out.println("          Position Uncertainty (based on NACp): " + opstatA.getEstimatedPositionUncertainty());
                System.out.println("          Has NIC supplement A: " + opstatA.getNICSupplementA());
                System.out.println("          Surveillance/Source Integrity Level (SIL): "
                        + opstatA.getSILEncoded() + " (" + opstatA.getSourceIntegrityLevel() + ")");
            }
            if (msg instanceof SurfaceOperationalStatusMsg) {
                SurfaceOperationalStatusMsg opstatS = (SurfaceOperationalStatusMsg) msg;
                System.out.println("          Navigation Accuracy Category for position (NACp): " + opstatS.getNACpEncoded());
                System.out.println("          Position Uncertainty (based on NACp): " + opstatS.getEstimatedPositionUncertainty());
                System.out.println("          Has NIC supplement A: " + opstatS.getNICSupplementA());
                System.out.println("          Aircraft/vehicle length: " + opstatS.getAircraftVehicleSize().getLength());
                System.out.println("          Aircraft/vehicle width: " + opstatS.getAircraftVehicleSize().getWidth());
                System.out.println("          Has track heading info: " + opstatS.hasTrackHeading());
                System.out.println("          Horizontal reference: " + (opstatS.isHeadingReferencedToMagneticNorth() ? "magnetic north" : "true north"));
            }
            if (msg instanceof AirborneOperationalStatusV2V3Msg) {
                AirborneOperationalStatusV2V3Msg v2v3 = (AirborneOperationalStatusV2V3Msg) msg;
                System.out.println("          Geometric vertical accuracy: " + v2v3.getGVAEncoded()
                        + " (" + v2v3.getGeometricVerticalAccuracy() + ")");
            }
            if (msg instanceof OperationalStatusV2V3Msg) {
                System.out.println("          Has SIL supplement: " + ((OperationalStatusV2V3Msg) msg).getSILSupplement());
            }

            // The capability class and operational mode fields each begin with a format selector
            // that decides the layout of the rest of the field, so their subfields are reached
            // through an object rather than off the message. Test it with instanceof and cast to
            // whichever interfaces the layout you care about implements.
            CapabilityClassCode cc = opstat.getCapabilityClass();
            System.out.println("          Capability class code: 0x" + Integer.toHexString(cc.getEncoded())
                    + " (format " + cc.getFormatSelector() + ")");
            if (cc instanceof KnownCapabilityClassCode) {
                System.out.println("          Has 1090 ES In: " + ((KnownCapabilityClassCode) cc).has1090ESIn());
            }
            if (cc instanceof AirborneCapabilityClassCode) {
                System.out.println("          Collision avoidance operational: "
                        + ((AirborneCapabilityClassCode) cc).isCollisionAvoidanceOperational());
            }
            if (cc instanceof SurfaceCapabilityClassCode) {
                System.out.println("          Low (<70W) TX power: " + ((SurfaceCapabilityClassCode) cc).isB2Low());
            }
            if (cc instanceof CapabilityClassCodeV2V3) {
                System.out.println("          Has UAT in: " + ((CapabilityClassCodeV2V3) cc).hasUATIn());
            }
            if (cc instanceof AirborneCapabilityClassCodeV1V2) {
                System.out.println("          Supports air-referenced velocity reports: "
                        + ((AirborneCapabilityClassCodeV1V2) cc).supportsARVReport());
            }
            if (cc instanceof SurfaceCapabilityClassCodeV2V3) {
                SurfaceCapabilityClassCodeV2V3 surface = (SurfaceCapabilityClassCodeV2V3) cc;
                System.out.println("          Has NIC supplement C: " + surface.getNICSupplementC());
                System.out.println("          Navigation Accuracy Category for velocity (NACv): "
                        + surface.getNACvEncoded() + " (" + surface.getHorizontalVelocityError() + ")");
            }
            if (cc instanceof AirborneCapabilityClassCodeV3) {
                AirborneCapabilityClassCodeV3 v3 = (AirborneCapabilityClassCodeV3) cc;
                System.out.println("          Transponder side indication: " + v3.getTransponderSideIndicationEncoded());
                System.out.println("          Tx power: " + v3.getTxPowerEncoded());
                System.out.println("          Reduced Capability Equipment: " + v3.getReducedCapabilityEquipmentEncoded());
                System.out.println("          Detect and Avoid: " + v3.getDetectAndAvoidEncoded());
            }

            // Every operational status message has this field. Version 0 defines no layout for
            // it, and says so through the object it returns rather than by lacking the accessor.
            OperationalModeCode om = opstat.getOperationalMode();
            System.out.println("          Operational mode code: 0x" + Integer.toHexString(om.getEncoded())
                    + " (format " + om.getFormatSelector() + ")");
            // one test for "did we understand this layout?", then the subfields every
            // defined layout answers
            if (om instanceof KnownOperationalModeCode) {
                KnownOperationalModeCode known = (KnownOperationalModeCode) om;
                System.out.println("          IDENT switch active: " + known.isIDENTSwitchActive());
                System.out.println("          Has TCAS resolution advisory: " + known.isCollisionAvoidanceResolutionAdvisoryActive());
            }
            if (om instanceof OperationalModeCodeV2V3) {
                OperationalModeCodeV2V3 v2v3 = (OperationalModeCodeV2V3) om;
                SystemDesignAssurance sda = v2v3.getSystemDesignAssurance();
                System.out.println("          System design assurance: " + v2v3.getSDAEncoded()
                        + " (" + sda.getSupportedFailureCondition()
                        + ", " + sda.getUndetectedFaultProbability()
                        + " per flight hour, " + sda.getDesignAssuranceLevel() + ")");
                System.out.println("          Uses single antenna: " + v2v3.hasSingleAntenna());
            }
            if (om instanceof SurfaceOperationalModeCodeV2V3) {
                System.out.println("          Encoded GPS antenna offset: "
                        + ((SurfaceOperationalModeCodeV2V3) om).getGPSAntennaOffsetEncoded());
            }
            if (om instanceof OperationalModeCodeV3) {
                System.out.println("          Mode S reply rate limiting: "
                        + ((OperationalModeCodeV3) om).isModeSReplyRateLimitingActive());
            }
        } else if (msg instanceof ACASResolutionAdvisoryMsg) {
            ResolutionAdvisory ra = ((ACASResolutionAdvisoryMsg) msg).getResolutionAdvisory();
            System.out.println("[" + icao24 + "]: ACAS resolution advisory: " + ra);
            if (ra instanceof ResolutionAdvisoryReport) {
                ResolutionAdvisoryReport report = (ResolutionAdvisoryReport) ra;
                System.out.println("          Terminated: " + report.isTerminated()
                        + ", threat identity type is " + report.getThreatIdentityType());
                ThreatIdentityData tid = report.getThreatIdentityData();
                if (tid != null && tid.hasTransponderAddress())
                    System.out.println("          Threat identity is 0x" + String.format("%06x", tid.getIcao24()));
                else if (tid != null)
                    System.out.println("          Threat altitude " + tid.getAltitude() + " ft, range "
                            + tid.getRange() + " NM");
            }
        } else if (msg instanceof CASOperationalCoordinationMsg) {
            CASOperationalCoordinationMsg cas = (CASOperationalCoordinationMsg) msg;
            System.out.println("[" + icao24 + "]: CAS Operational Coordination, multiple threat: " + cas.isMultipleThreatBit());
            System.out.println("          Threat identity is 0x" + String.format("%06x", cas.getThreatIdentityAircraftAddress()));
        } else if (msg instanceof UASRPASContingencyMsg) {
            UASRPASContingencyMsg uas = (UASRPASContingencyMsg) msg;
            System.out.println("[" + icao24 + "]: UAS/RPAS Contingency, plan: " + uas.getContingencyPlan().getText());
            if (uas.isValid()) {
                System.out.println("          " + (uas.isNextTCP() ? "Next" : "Current") + " TCP altitude is "
                        + uas.getTcpAltitude() + "ft");
                System.out.println("          TCP position is " + uas.getTcpLatitude() + ", " + uas.getTcpLongitude());
            }
        } else if (msg instanceof VelocityOverGroundMsg) {
            VelocityOverGroundMsg veloc = (VelocityOverGroundMsg) msg;
            System.out.println("[" + icao24 + "]: Ground Speed: " + (veloc.hasVelocity() ? veloc.getGroundSpeed() : "unknown") + " kt");
            Double track = veloc.getTrueTrackAngle();
            System.out.println("          True Track: " + (track != null ? track + " °"
                    : veloc.hasVelocity() ? "undefined, not moving" : "unknown"));
            System.out.println("          Vertical rate: " + (veloc.hasVerticalRate() ? veloc.getVerticalRate() : "unknown") + " ft/min");

            // the IFR capability flag is carried by the version 0 and 1 velocity messages
            if (veloc instanceof IFRCapabilityMsg)
                System.out.println("          Has IFR capability: " + ((IFRCapabilityMsg) veloc).hasIFRCapability());
        } else if (msg instanceof TargetStateAndStatusMsg) {
            TargetStateAndStatusMsg tStatus = (TargetStateAndStatusMsg) msg;
            System.out.println("[" + icao24 + "]: Target State and Status reported");
            System.out.println("          Navigation Accuracy Category for position (NACp): "
                    + tStatus.getNACpEncoded());
            System.out.println("          Has operational TCAS: " + tStatus.hasOperationalTCAS());
            System.out.println("          Surveillance/Source Integrity Level (SIL): "
                    + tStatus.getSILEncoded() + " (" + tStatus.getSourceIntegrityLevel() + ")");
            System.out.println("          Has SIL supplement: " + tStatus.getSILSupplement());
            // version 3 no longer transmits the barometric altitude integrity code
            if (tStatus instanceof NICBaroMsg)
                System.out.println("          Barometric altitude cross-checked: "
                        + ((NICBaroMsg) tStatus).getBarometricAltitudeIntegrityCode());
            if (tStatus.hasSelectedAltitude()) {
                System.out.println("          Selected altitude: " + tStatus.getSelectedAltitude() + " ft");
            } else {
                System.out.println("          No selected altitude info");
            }
            if (tStatus.hasSelectedHeading()) {
                System.out.println("          Selected heading: " + tStatus.getSelectedHeading() + "°");
            } else {
                System.out.println("          No selected heading info");
            }

            // versions 2 and 3, ADS-B and ADS-R, add the source of the selected altitude, the barometric pressure
            // setting and the autopilot and navigation modes
            if (msg instanceof TargetStateAndStatusV2V3Msg) {
                TargetStateAndStatusV2V3Msg v2v3 = (TargetStateAndStatusV2V3Msg) msg;
                printSelectedAltitudeSourceAndPressure(v2v3.isFMSSelectedAltitude(),
                        v2v3.hasBarometricPressureSetting(), v2v3.getBarometricPressureSetting());
                printModes(v2v3.hasMode(), v2v3.hasAutopilotEngaged(), v2v3.hasVNAVModeEngaged(),
                        v2v3.hasActiveAltitudeHoldMode(), v2v3.hasActiveApproachMode(), v2v3.hasLNAVModeEngaged());
            }
        } else if (msg instanceof HVAPositionMsg) {
            HVAPositionMsg hvaPos = (HVAPositionMsg) msg;
            System.out.println("[" + icao24 + "]: HVA Position reported");
            System.out.println("          Geometric altitude (HAE): " + (hvaPos.hasHVAGeometricAltitude() ? hvaPos.getHVAGeometricAltitude() : "unknown") + " ft");
            System.out.println("          Latitude: " + hvaPos.getHVALatitude() + "°");
            System.out.println("          Longitude: " + hvaPos.getHVALongitude() + "°");
        } else if (msg instanceof HVAVelocityMsg) {
            HVAVelocityMsg hvaVel = (HVAVelocityMsg) msg;
            System.out.println("[" + icao24 + "]: HVA Velocity reported");
            System.out.println("          East/West velocity: " + (hvaVel.hasHVAEastWestVelocity() ? hvaVel.getHVAEastWestVelocity() : "unknown") + " kt");
            System.out.println("          North/South velocity: " + (hvaVel.hasHVANorthSouthVelocity() ? hvaVel.getHVANorthSouthVelocity() : "unknown") + " kt");
            System.out.println("          Vertical rate: " + (hvaVel.hasHVAVerticalRate() ? hvaVel.getHVAVerticalRate() : "unknown") + " ft/min");
            if (hvaVel.hasPIC())
                System.out.println("          Radius of Containment: " + hvaVel.getContainmentRadius()
                        + " (" + hvaVel.getContainmentRadius().getGuaranteedUpperBound() + " m)");
            else
                System.out.println("          Radius of Containment: unknown");
        } else if (msg instanceof WxAIREPAircraftStateMsg) {
            WxAIREPAircraftStateMsg wxState = (WxAIREPAircraftStateMsg) msg;
            System.out.println("[" + icao24 + "]: Wx AIREP Aircraft State reported");
            System.out.println("          Aircraft configuration: " + wxState.getAircraftConfigurationEncoded());
            System.out.println("          Aircraft type: " + (wxState.hasAircraftType() ? String.valueOf(wxState.getAircraftType()) : "unknown"));
            System.out.println("          Gross weight: " + (wxState.hasGrossWeight() ? ">= " + wxState.getGrossWeight() : "unknown") + " lbs");
            System.out.println("          Wingspan: "
                    + (wxState.hasWingspan() ? wxState.getWingspan() + " ft" : "unknown"));
        } else if (msg instanceof WxAIREPWeatherStateMsg) {
            WxAIREPWeatherStateMsg wxWeather = (WxAIREPWeatherStateMsg) msg;
            System.out.println("[" + icao24 + "]: Wx AIREP Weather State reported");
            System.out.println("          Icing status: " + wxWeather.getIcingStatusEncoded());
            System.out.println("          Wind quality indicator: " + wxWeather.getWindQualityIndicatorEncoded());
            System.out.println("          Wind speed: " + (wxWeather.hasWindSpeed() ? wxWeather.getWindSpeed() + " kt" : "unknown"));
            System.out.println("          Wind direction: " + (wxWeather.hasWindDirection() ? ">= " + wxWeather.getWindDirection() : "unknown") + "°");
            System.out.println("          Air temperature (" + (wxWeather.isStaticAirTemperature() ? "static" : "total") + "): " +
                    (wxWeather.hasAirTemperature() ? wxWeather.getAirTemperature() + "°C" : "unknown"));
            System.out.println("          Airspeed (" + (wxWeather.isTrueAirspeed() ? "TAS" : "IAS") + "): " +
                    (wxWeather.hasAirspeed() ? ">= " + wxWeather.getAirspeed() : "unknown") + " kt");
        } else if (msg instanceof WxAIREPAlternateWeatherStateMsg) {
            WxAIREPAlternateWeatherStateMsg wxAltWeather = (WxAIREPAlternateWeatherStateMsg) msg;
            System.out.println("[" + icao24 + "]: Wx AIREP Alternate Weather State reported");
            System.out.println("          Icing status: " + wxAltWeather.getIcingStatusEncoded());
            System.out.println("          Roll angle: " + (wxAltWeather.hasRollAngle() ? wxAltWeather.getRollAngle() : "unknown") + "°");
            System.out.println("          Heading (" + (wxAltWeather.isHeadingReferencedToMagneticNorth() ? "magnetic" : "true") + "): " +
                    (wxAltWeather.hasHeading() ? ">= " + wxAltWeather.getHeading() : "unknown") + "°");
            System.out.println("          Air temperature (" + (wxAltWeather.isStaticAirTemperature() ? "static" : "total") + "): " +
                    (wxAltWeather.hasAirTemperature() ? wxAltWeather.getAirTemperature() + "°C" : "unknown"));
            System.out.println("          Airspeed (" + (wxAltWeather.isTrueAirspeed() ? "TAS" : "IAS") + "): " +
                    (wxAltWeather.hasAirspeed() ? ">= " + wxAltWeather.getAirspeed() : "unknown") + " kt");
        } else if (msg instanceof WxPIREPFlightWeatherMsg) {
            WxPIREPFlightWeatherMsg pirep = (WxPIREPFlightWeatherMsg) msg;
            System.out.println("[" + icao24 + "]: Wx PIREP Flight Weather reported");
            System.out.println("          PIREP time: " + (pirep.hasPIREPTime() ? pirep.getPIREPTime() + " min ago" : "unknown"));
            System.out.println("          Flight visibility: " + (pirep.hasFlightVisibility() ? pirep.getFlightVisibility() + " SM" : "unknown"));
            System.out.println("          Flight weather: " + pirep.getFlightWeather1().getText() + ", " +
                    pirep.getFlightWeather2().getText() + ", " + pirep.getFlightWeather3().getText());
            System.out.println("          Layer A: " + layer(pirep.getLayer()));
        } else if (msg instanceof WxPIREPTempWindTurbulenceMsg) {
            WxPIREPTempWindTurbulenceMsg pirep = (WxPIREPTempWindTurbulenceMsg) msg;
            System.out.println("[" + icao24 + "]: Wx PIREP Temp, Wind & Turbulence reported");
            System.out.println("          Air temperature (" + (pirep.isStaticAirTemperature() ? "static" : "total") + "): " +
                    (pirep.hasAirTemperature() ? pirep.getAirTemperature() + "°C" : "unknown"));
            System.out.println("          Wind: " + (pirep.hasWindDirection() ? pirep.getWindDirection() + "° magnetic" : "unknown") +
                    " at " + (pirep.hasWindSpeed() ? pirep.getWindSpeed() + " kt" : "unknown"));
            System.out.println("          Turbulence: " + pirep.getTurbulenceIntensity().getText() + ", " +
                    pirep.getTurbulenceDuration().getText() + ", " + pirep.getTurbulenceLocation().getText());
            System.out.println("          Layer B: " + layer(pirep.getLayer()));
        } else if (msg instanceof WxPIREPHazardousWeatherMsg) {
            WxPIREPHazardousWeatherMsg pirep = (WxPIREPHazardousWeatherMsg) msg;
            System.out.println("[" + icao24 + "]: Wx PIREP Hazardous Weather reported");
            System.out.println("          Icing: " + pirep.getIcing().getText());
            System.out.println("          Airspeed change: " + (pirep.hasAirspeedChange() ? pirep.getAirspeedChange() + " kt" : "unknown") +
                    " at " + (pirep.hasWindShearHeight() ? pirep.getWindShearHeight() + " ft AGL" : "unknown height"));
            System.out.println("          Runway: " + (pirep.isWithdrawLast() ? "withdraw last PIREP" :
                    pirep.hasRunwayNumber() ? pirep.getRunwayNumber() + " (" + pirep.getRunwayPosition().getText() + "), braking action " +
                            pirep.getBrakingAction().getText() : "unknown"));
            System.out.println("          Turbulence type: " + pirep.getTurbulenceType().getText());
            System.out.println("          Layer C: " + layer(pirep.getLayer()));
        } else if (msg instanceof TypeCodedExtendedSquitter) {
            System.out.println("[" + icao24 + "]: Unknown extended squitter with type code " + ((TypeCodedExtendedSquitter) msg).getFormatTypeCode() + "!");
        } else if (msg instanceof ShortACAS) {
            ShortACAS acas = (ShortACAS) msg;
            System.out.println("[" + icao24 + "]: Altitude is " + acas.getAltitude() + "ft and ACAS is " +
                    acasStatus(acas));
            System.out.println("          A/C is " + (acas.isAirborne() ? "airborne" : "on the ground") +
                    " and sensitivity level is " + acas.getSensitivityLevel());
        } else if (msg instanceof AltitudeReply) {
            AltitudeReply alti = (AltitudeReply) msg;
            System.out.println("[" + icao24 + "]: Short altitude reply: " + alti.getAltitude() + "ft");
        } else if (msg instanceof IdentifyReply) {
            IdentifyReply identify = (IdentifyReply) msg;
            System.out.println("[" + icao24 + "]: Short identify reply: " + identify.getIdentity());
        } else if (msg instanceof AllCallReply) {
            AllCallReply allcall = (AllCallReply) msg;
            System.out.println("[" + icao24 + "]: All-call reply for " + Tools.toHexString(allcall.getInterrogatorCode()) +
                    " (" + (allcall.hasValidInterrogatorCode() ? "valid" : "invalid") + ")");
        } else if (msg instanceof LongACAS) {
            LongACAS long_acas = (LongACAS) msg;
            System.out.println("[" + icao24 + "]: Altitude is " + long_acas.getAltitude() + "ft and ACAS is " +
                    acasStatus(long_acas));
            System.out.println("          A/C is " + (long_acas.isAirborne() ? "airborne" : "on the ground") +
                    " and sensitivity level is " + long_acas.getSensitivityLevel());
            ResolutionAdvisoryState ra = long_acas.getResolutionAdvisory();
            if (ra != null)
                System.out.println("          RAC is " + ra.getRACRecordEncoded() + " (" + ra.getRAMessageFormat()
                        + ", MTE=" + ra.isMultipleThreatEncounter() + ")");
            else
                System.out.println("          No coordination reply");
            System.out.println("          Maximum airspeed is " + long_acas.getMaximumAirspeed() + "kn.");
        } else if (msg instanceof MilitaryExtendedSquitter) {
            MilitaryExtendedSquitter mil = (MilitaryExtendedSquitter) msg;
            System.out.println("[" + icao24 + "]: Military ES of application " + mil.getApplicationField());
            System.out.println("          Message is 0x" + Tools.toHexString(mil.getMessage()));
        } else if (msg instanceof CommBAltitudeReply) {
            CommBAltitudeReply commBaltitude = (CommBAltitudeReply) msg;
            System.out.println("[" + icao24 + "]: Long altitude reply: " + commBaltitude.getAltitude() + "ft");
        } else if (msg instanceof CommBIdentifyReply) {
            CommBIdentifyReply commBidentify = (CommBIdentifyReply) msg;
            System.out.println("[" + icao24 + "]: Long identify reply: " + commBidentify.getIdentity());
        } else if (msg instanceof CommDExtendedLengthMsg) {
            CommDExtendedLengthMsg commDELM = (CommDExtendedLengthMsg) msg;
            System.out.println("[" + icao24 + "]: ELM message w/ sequence no " + commDELM.getSequenceNumber() +
                    " (ACK: " + commDELM.isAck() + ")");
            System.out.println("          Message is 0x" + Tools.toHexString(commDELM.getMessage()));
        } else if (msg.getClass() == ModeSDownlinkMsg.class) {
            System.out.println("[" + icao24 + "]: Unknown message with DF " + msg.getDownlinkFormat());
        }
    }

    private static String layer(Layer layer) {
        return layer.getHeightType().getText() + " at " + (layer.hasHeight() ? layer.getHeight() + " ft MSL" : "unknown height") +
                ", thickness " + (layer.isInLayer() ? "in layer" : layer.hasThickness() ? layer.getThickness() + " ft" : "unknown") +
                ", coverage " + layer.getCoverage().getText();
    }

    private static String acasStatus(AirAirSurveillanceReply reply) {
        if (reply.isAcquisitionReply())
            return "not reported (acquisition reply, maximum airspeed " + reply.getMaximumAirspeed() + " kt).";
        Boolean operating = reply.hasOperatingACAS();
        return operating == null ? "not reported." : operating ? "operating." : "not operating.";
    }

    private static void printSelectedAltitudeSourceAndPressure(boolean fms, boolean hasPressure, Float pressure) {
        System.out.printf("          Selected altitude is derived from %s\n", fms ? "FMS" : "MCP/FCU");
        if (hasPressure) {
            System.out.println("          Barometric pressure setting: " + pressure + " mbar");
        } else {
            System.out.println("          No barometric pressure setting info");
        }
    }

    private static void printModes(boolean hasMode, Boolean autopilot, Boolean vnav, Boolean altitudeHold,
                                   Boolean approach, Boolean lnav) {
        if (hasMode) {
            System.out.printf("          Autopilot is%s engaged\n", autopilot ? "" : " not");
            System.out.printf("          VNAV mode is%s engaged\n", vnav ? "" : " not");
            System.out.printf("          Altitude hold mode is%s engaged\n", altitudeHold ? "" : " not");
            System.out.printf("          Approach mode is%s engaged\n", approach ? "" : " not");
            System.out.printf("          LNAV mode is%s engaged\n", lnav ? "" : " not");
        } else {
            System.out.println("          No MCP/FCU mode info");
        }
    }

    public static void main(String[] args) throws Exception {
        // iterate over STDIN
        Scanner sc = new Scanner(System.in, "UTF-8");
        ExampleDecoder dec = new ExampleDecoder();
        Position rec = new Position(0., 0., 0.);
        while (sc.hasNext()) {
            String[] values = sc.nextLine().split(",");

            if (values.length == 5) {
                // time,serial,lat,lon,msg
                rec.setLatitude(Double.parseDouble(values[2]));
                rec.setLongitude(Double.parseDouble(values[3]));
                dec.decodeMsg(Instant.ofEpochMilli((long) (Double.parseDouble(values[0]) * 1000)), values[4], rec);
            } else if (values.length == 4) {
                // time,lat,lon,msg
                rec.setLatitude(Double.parseDouble(values[1]));
                rec.setLongitude(Double.parseDouble(values[2]));
                dec.decodeMsg(Instant.ofEpochMilli((long) (Double.parseDouble(values[0]) * 1000)), values[3], rec);
            } else if (values.length == 2) {
                // time,msg
                dec.decodeMsg(Instant.ofEpochMilli((long) (Double.parseDouble(values[0]) * 1000)), values[1], null);
            }
        }
        sc.close();
    }
}
