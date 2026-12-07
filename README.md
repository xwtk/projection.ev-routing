# EV Routing

Battery and charging stops in Apple Maps and Google Maps.

A [NEMESIS](https://github.com/xwtk/hmg_nemesis) package (`id=projection.ev-routing`) for the Gen5W head unit. Install it from the NEMESIS Package Store.

## Building

- Package zip: `python3 tools/make_nemesis_package.py <this folder> -o projection.ev-routing.zip` from the NEMESIS repository.
- LivePatch packs (`files/porter/`) are made with the NEMESIS porter (`porter/`, `tools/porter.sh`). The stock head-unit
  apps they are made from belong to the manufacturer and are not published (`native/porter/` stays out of git).
- The smali packs and `bin/livepatch` are built with [projection-tools](https://github.com/xwtk/projection-tools), which also needs [projection.carplay-aa](https://github.com/xwtk/projection.carplay-aa)'s `native/livepatch`.

## History

Moved out of [hmg_nemesis](https://github.com/xwtk/hmg_nemesis) (`NEMESIS Source/packages/projection.ev-routing`) at commit `41ae0bc`, with its history. Older history
(before the `Sources/` to `NEMESIS Source/` move on 2026-11-15) is in that repository.

## License

GPL-3.0-or-later, with parts under AGPL-3.0: see `NOTICE.md`, `LICENSE` and any `LICENSE.*`.
