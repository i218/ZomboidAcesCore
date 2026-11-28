# Project Aces Core

A shared aircraft and vehicle framework for Project Zomboid Build 42. Aircraft packs are distributed separately. The optional Aces Java support uses Zombie Buddy for the full flight and rendering features.

## Documentation

Browse the [Project Aces Core Wiki](https://github.com/i218/ZomboidAcesCore/wiki).

- [Core feature and settings reference (RU)](docs/CORE-REFERENCE.ru.md)
- [How to build an aircraft pack (RU)](docs/AIRCRAFT-AUTHORING.ru.md)
- [Aircraft and carrier API contracts (RU)](docs/AIRCRAFT-API.ru.md)
- [Aircraft development and release checklists (RU)](docs/AIRCRAFT-CHECKLISTS.ru.md)

## Downloads

Use the game ZIP under [GitHub Releases](https://github.com/i218/ZomboidAcesCore/releases). The separate sources ZIP contains the maintained code, build tools and approved asset inputs. Neither archive contains local development files.

## Vehicle transport API

Transport add-ons can load `VSC/VehicleTransport` on the server or in solo. `capture(vehicle)` produces versioned data suitable for server ModData. `spawn(state, square, heading)` returns the candidate and whether the native format was restored. Call `restore(state, candidate, native)` and require a successful result before committing the slot. The add-on owns permission checks, placement clearance, removal, rollback and its receipt.

The Lua representation covers the ordinary vehicle fields, installed parts, ignition item, fuel and nested cargo. With Core's Java support the module also stores the stock vehicle record, checks native part and key serialization, and can confirm that the receipt reached the world's vehicle database. Existing native carriers can call `VSCVerifyVehicleTransportPayload` with their stock payload before publishing a restored vehicle.

## Mod ID

The Core Mod ID is `ProjectAcesCore`. For an existing save, enable Project Aces Core in that save's mod list. For a dedicated server, replace the exact `VehicleSystemsCore` entry in `Mods=` with `ProjectAcesCore`. Keep the Workshop item ID `3824474925` in `WorkshopItems=`.

The in-game and sandbox setting keys retain their existing storage names so current settings carry over.

## Build

Run `python build-workshop.py` to assemble a local Workshop package. For GitHub ZIPs, run `python tools/github-release.py`. Building the optional Java component requires a local copy of the game and the Zombie Buddy SDK.

## License

See [permissions and third-party notices](LICENSE.md).
