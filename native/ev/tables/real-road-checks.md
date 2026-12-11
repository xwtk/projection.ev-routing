# Real-road checks, one EV6

Against `Tables.WH_PER_M` for `ev6-lr` (107.4, 112.5, 121.6, 136.3, 159.5, 178.4, 199.6, 227.0,
256.7, 288.9 Wh/km at 27, 45, 60, 75, 90, 100, 110, 120, 130, 140 km/h), from one 2022 Kia EV6
(US, GT-Line AWD, 77.4 kWh, firmware 260507), on its own driving.

The tables exclude climate and auxiliaries, so the matching column is Kia Connect's trip report,
which splits a drive into Drivetrain, Climate, Accessories, Battery care and Regeneration.
**Drivetrain** is the quantity to compare, and it is net of regeneration.

## Regeneration is already inside Drivetrain

For 2026-12-09 the car's own log gives 41.7 km and 6.16 kWh from the BMS, 147.7 Wh/km. The portal
reports the same drive as two trips totalling 40.0 km and 5,681 Wh of "Electricity Used", 142.0
Wh/km - 4 % apart. "Used" is the sum of the five columns, so a *gross* Drivetrain would put that
drive's net consumption at 58 Wh/km, which no EV6 does. Drivetrain is net, which is what the model
produces: a share of braking energy recovered.

## Two checks

| drive | average speed | Drivetrain measured | `ev6-lr` | gap |
|---|---|---|---|---|
| 2026-12-09, two local legs | ~50 km/h | 114 Wh/km | 115.5 | -1 % |
| 2026-11-28, 1,050 mi over 16.8 h | 101 km/h | 164 Wh/km | 181 | -9 % |

The first is two 12.43 mi runs of the same route in opposite directions - 110 and 174 Wh/km of
"Used" - so it averages equal climbs and descents.

The second is the larger sample by distance and the weaker check: it ran westward from North
Carolina to Texas, a net descent, and the altitude terms are part of the profile, so part of the gap
is the route. It needs a flat route before it counts against the table.

## Still open here

Both points are averages over real traffic. Neither is a steady-speed measurement, and EPA's cycles
supply nothing above ~96 km/h, which is where the 130 and 140 km/h points are extrapolated. Flat
local driving at a spread of steady speeds, Drivetrain against the table, is what would close it.

## Independent cross-checks

- **EVKX** (evkx.net, EV6 Long Range AWD GEN1) reports 180, 220 and 240 Wh/km at 90, 112 and 120
  km/h in its own ideal conditions. Those are totals, so they bound the table's drivetrain figures
  from above rather than test them; the shape is consistent.
- **Altitude terms.** The same 12.43 mi route driven both ways differs by about 1.3 kWh in the
  portal's energy - roughly 300 m of net elevation, or 4.3 Wh/m. The table's own values are 6.43
  Wh/m up and 5.17 down, so any route with a known profile tests both directly.
- **Charging sessions.** Eight DC sessions in one week on this car averaged 69, 111 and 215 kW over
  overlapping SOC bands, entirely by station. That is the case `ChargeCurve`'s best-session rule is
  for: a mean would have learned a curve the car is not limited to.

## Sources

Measured on the car: Kia Connect's trip report (per-trip Drivetrain, Climate, Accessories, Battery
care, Regeneration and distance), the seconds-resolution BMS log the head unit writes, and the home
charger's per-session energy. EVKX is public. Nothing is taken from another project's data.

## The car's own DC taper (10 Dec)

Filtering the head unit's EV logs for `fast_charging_raw == 1` gives 8 real DC sessions, 333.9 kWh
battery-side in total, all on 27-29 Nov. No adapter, app export or network account was needed.

Best 60-second window per band, which is the closest a session comes to the car's capability:

| SoC | best 60 s | station |
|---|---|---|
| 0-10 % | 79 kW | Phillips 66 (ramp-up) |
| 10-20 % | 187 | Meridian MS |
| 20-30 % | 204 | Meridian MS |
| 30-40 % | 209 | EA 10:29 |
| 40-50 % | 209 | EA 10:29 |
| 50-60 % | 207 | EA 10:29 |
| 60-70 % | 164 | EA 10:29 |
| 70-80 % | 145 | EA 17:51 |
| 80-90 % | 112 | iONNA |
| 90-100 % | 44 | unnamed, 27 Nov |

The eight sessions, energy from the log's own battery-side column:

| SoC | minutes | kWh | average kW |
|---|---|---|---|
| 36.5 -> 92.0 | 35.7 | 40.86 | 69 |
| 32.0 -> 85.5 | 20.4 | 38.82 | 114 |
| 13.0 -> 80.0 | 18.7 | 47.32 | 152 |
| 18.0 -> 80.5 | 23.8 | 44.09 | 111 |
| 12.5 -> 63.0 | 14.7 | 34.99 | 143 |
| 21.5 -> 80.0 | 16.3 | 41.87 | 154 |
| 32.0 -> 80.5 | 15.5 | 34.66 | 134 |
| 7.0 -> 80.0 | 27.8 | 51.34 | 111 |

Single samples are not usable. The logged energy column is coarse, so the same levels recur across
sessions and across different stations, and one 5-second power figure carries roughly 50 kW of step.
One sample in 2,074 reads 251 kW and only two pass 235. Sustained 30-second peaks top out at
209-215 kW, and the owner has read 242 kW on the display.

This is the spread `ChargeCurve`'s best-session rule exists for: the same car averaged 111, 114, 134,
143, 152 and 154 kW over six sessions in three days at overlapping state of charge, and it was the
stations doing it.

## Capacity and charging efficiency, from one matched charge

The home charger's export and the EV logs overlap, so one charge can be read from both ends:

| | |
|---|---|
| charger delivered, 29 Nov 01:37 session | **52.959 kWh AC** |
| BMS energy into the pack | **45,942 Wh** |
| display SoC span | **65.0 %** |
| AC efficiency | **86.8 %** |
| exposed window | **70.7 kWh**, or 709 Wh/% |

709 Wh/% is the same figure the 81 BMS-versus-SoC level pairs give, and 70.7 kWh agrees with the DC
session energies (70.6 kWh). Three methods land at 70.6-70.7 kWh while the nameplate is 74 kWh, so
about 3.3 kWh looks like reserve rather than degradation.

Both figures are floors. With the car plugged in, a remote start draws from the wall rather than the
pack, so the charger's number can only overstate what the battery took. That is also why one 2025
session reads 78.59 kWh, above the pack's own 77.4 kWh gross.

**This bears on the question the tables' README leaves open.** It takes EPA's results to be energy
from the charger and multiplies by an assumed 90 % charging efficiency. The measurement above is
charger-to-pack on this car, on a Level 2 charge: 86.8 %, and a floor.

**The 10 December charge gives the same figure without the floor, and splits it.** A second matched
Level 2 charge took the car from 58 % to 100 % display:

| measured where | kWh | efficiency |
|---|---|---|
| wall (the charger's own meter) | 35.0396 | |
| the car's `Cumulative Energy Charged` (6,359.1 -> 6,393.1) | 34.0 | **97.0 %** |
| into the pack (BMS energy, 39,064 -> 70,622 Wh) | 31.558 | **92.8 %** |
| wall to pack | | **90.1 %** |

The counter lands between the two because it reads at the **onboard charger's DC output** - after the
OBC's own loss, before the cable, contactor and pack losses. (Its own Ah agrees with its kWh at ~740 V,
which is pack voltage, so it is an electrical measurement rather than a nominal one.) That is also why
it must not be used for capacity: 34.0 kWh over a 42 % span reads as 81 kWh, where the pack exposes
70.6.

So the assumed 90 % resolves into two stages, and the total lands on 90.1 %. **If EPA's results are
energy from the wall, 90 % is right. If they are energy at the OBC's output, the figure should be
92.8 %.**

## What these figures are not comparable to

The fitted steady-speed bands measured on the same car (184, 148, 157, 188, 172, 182, 187, 212, 243
Wh/km from 25-30 up to 120-130 km/h) are **total** consumption, climate and auxiliaries included, so
they are not comparable to `Tables.WH_PER_M`, which excludes both. At 50 km/h they read about 35
Wh/km above the table, which is roughly the climate and accessory draw Kia's own trip report shows
over the same drives. Drivetrain is the comparable column, and it is what the checks above use.

## Measured consumption, in the comparable column

Kia's trip report gives per-trip Drivetrain energy, which is the quantity the tables model. Two
aggregates, and one warning about using single trips for this.

**28 Nov, the drive home.** Nine legs, 1,687 km, average 101 km/h, drivetrain 276,560 Wh, so
**163.9 Wh/km**. The table gives 178-200 over 100-110 km/h, so the car reads about 10 % below it.
That day ran westward from North Carolina to Texas, a net descent, and the altitude terms carry it,
so part of that gap is the route rather than the table.

| leg | km | km/h | Wh/km |
|---|---|---|---|
| 06:39 | 175.0 | 101 | 191.7 |
| 08:55 | 253.0 | 103 | 134.0 |
| 11:48 | 222.0 | 103 | 150.7 |
| 13:36 | 257.0 | 101 | 137.6 |
| 16:25 | 151.0 | 108 | 186.9 |
| 18:27 | 178.0 | 109 | 185.8 |
| 20:27 | 186.0 | 108 | 177.1 |
| 22:27 | 58.0 | 103 | 194.2 |
| 23:27 | 207.0 | 108 | 168.0 |

**Local driving.** Eight legs between 23 and 27 Nov and 9 Dec, all 43-55 km/h, averaging
**128 Wh/km** against the table's 112-122 at 45-60 km/h, so the car reads about 9 % above it.

**Do not use single trips for this.** The nine legs above average 164 Wh/km but range from 134 to
194 at the same 101-109 km/h, and the 9 Dec pair is the same 12.43 mi route in each direction at
89.7 and 139.0 Wh/km. Elevation, wind and traffic move one leg by a fifth either way, which is more
than the difference being looked for. The aggregates are the smallest window that holds still.
