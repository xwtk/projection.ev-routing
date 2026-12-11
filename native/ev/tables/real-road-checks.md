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
