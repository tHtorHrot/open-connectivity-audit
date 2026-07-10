# Field survey guide

## Recommended unit of observation

Use one record for one operator at one location and one time.

Example:

```text
Route R01, point P03, Operator A = one record
Route R01, point P03, Operator B = another record
```

## Minimum field equipment

- Android phone with Open Connectivity Audit
- a network-monitoring application supported by the handset
- active SIM for each operator being tested
- power bank
- route map and point list
- optional speed-test application

## Standard procedure at each point

1. Stop moving and stand in the planned position.
2. Turn off Wi-Fi and VPN when measuring cellular service.
3. Wait 30 to 60 seconds for the serving cell to stabilize.
4. Capture GPS and aim for an accuracy of 10 metres or better where practical.
5. Read the primary or serving cell, not the neighbour-cell list.
6. Enter operator, technology, band, CI/NCI, PCI, RSRP, RSRQ, and SINR/SNR.
7. Save the record.
8. Repeat for another operator only when the device and SIM setup supports a fair comparison.

## Route design

A basic urban survey can combine:

- systematic points every 150 to 250 metres
- denser points in compact settlements and narrow streets
- intersections, public facilities, commercial centres, and coastline or terrain transitions
- additional points where the technology drops, RSRP changes sharply, SINR becomes negative, or residents report a problem

Do not measure every small alley. Select representative parallel alleys, long dead ends, high-density blocks, and areas shielded by buildings or terrain.

## Recommended radio interpretation

These are operational categories, not legal standards:

| RSRP | Working category |
|---:|---|
| ≥ -80 dBm | Excellent |
| -81 to -90 dBm | Good |
| -91 to -100 dBm | Moderate |
| -101 to -110 dBm | Poor |
| < -110 dBm | Very poor |

Interpret RSRP together with RSRQ, SINR/SNR, technology, and service usability. A strong RSRP does not guarantee good throughput under interference or congestion.

## Quality control

Before the main survey, pilot at least five points and verify:

- GPS permissions and accuracy
- correct negative-number entry
- local persistence after closing the app
- editing and deletion
- API V3 connection
- synchronization and duplicate-safe re-synchronization
- dashboard map placement
- JSON/CSV and database backups

Repeat selected priority points at different times to distinguish radio coverage from network congestion.
