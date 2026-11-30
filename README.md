# NBTManager

Fabric client mod that opens an item editor on Alt+left-click in the inventory and sends the edits to the server. Type: Fabric client mod. Companion server plugin: `NBTManagerPlugin`.

## Requirements
- Minecraft 1.21.11, Java 21, Fabric Loader 0.18.4 or newer, Fabric API 0.141.3+1.21.11 or newer
- Server plugin `NBTManagerPlugin` 1.0.0 (the mod does nothing on servers without it)

## Build and run
```bash
./gradlew build      # build/libs/NBTManager-<version>.jar
./gradlew runClient  # Minecraft 1.21.11 dev client
```
The Gradle wrapper is not committed; create it once with `gradle wrapper`. Versions of Yarn, Loader and Fabric API are in `gradle.properties`.

## Architecture
```text
src/client/java/net/dvmn2/nbtmanager/client
├── NBTManagerClient          entry point: registers payloads, receivers, commands
├── NBTManagerConfig          config/nbtmanager.json
├── NBTManagerController      click handling and server message reactions
├── mixin/                    HandledScreenMixin
├── network/                  payload records, ItemData, NBTManagerProtocol
├── state/                    NBTManagerState (hello, pending open request)
├── command/                  /nbtm tree
└── gui/                      EditorScreen, ItemPreview, RegistryIds, tab/*
```

| Class | Responsibility |
|---|---|
| `HandledScreenMixin` | injects at the head of `HandledScreen#mouseClicked` and passes the focused slot to the controller |
| `NBTManagerController` | decides whether a click opens the editor; opens `EditorScreen` when the item arrives |
| `EditorScreen` | tabs, Save/Cancel, preview, unsaved-changes guard |
| `EditorTab` and subclasses | one editor page each: draft, paged rows, lenient `merge`, strict `validate` |
| `ItemPreview` | builds the approximate preview stack from the client's item and the draft |
| `NBTManagerProtocol` | protocol constants, safe decoding, collection limits |

Threading: everything runs on the client thread. Receivers move to it with `context.client().execute(...)`.

Lifecycle: the entry point registers payload types, receivers, the disconnect hook and the commands. `NBTManagerState` is cleared on disconnect.

## Public API
None.

## Protocol
Protocol version 1; the format of each message is in the Javadoc of the payload class.

| Channel | Direction | Protocol | Class |
|---|---|---|---|
| `dvmn2:nbtm_hello` | S2C | 1 | `HelloPayload` |
| `dvmn2:nbtm_open` | C2S | 1 | `OpenPayload` |
| `dvmn2:nbtm_item` | S2C | 1 | `ItemPayload` |
| `dvmn2:nbtm_save` | C2S | 1 | `SavePayload` |
| `dvmn2:nbtm_result` | S2C | 1 | `ResultPayload` |
| `dvmn2:nbtm_preview_req` | C2S | 1 | `PreviewRequestPayload` |
| `dvmn2:nbtm_preview_res` | S2C | 1 | `PreviewResponsePayload` |

A message with another protocol number, or a malformed one, is drained and ignored; it never disconnects the client. Server-bound payloads only implement encoding and client-bound payloads only decoding; the unused half of each codec throws, because the game never calls it.

## Data and files
`config/nbtmanager.json` (written atomically):

```json
{
  "enabled": true,
  "modifier": "alt"
}
```
No cache and no downloads.

## Conventions and constraints
- The mixin is used because Fabric's screen mouse event does not expose the hovered slot and its handler signature changed with `Click` in 1.21.9. The injector is a few lines and calls the controller.
- The modifier key is configurable in `config/nbtmanager.json` and by `/nbtm modifier`, instead of a Controls key binding, because a binding cannot express "modifier plus mouse button" and the key binding API changed in 1.21.9.
- The editor opens only from the survival inventory screen and only on slots of the player's own inventory (not on crafting slots, containers or the creative screen). Slot indices equal Bukkit's inventory indices.
- The text preview is rendered by the server (component JSON), because the client has no MiniMessage parser. Texts are requested after a 300 ms pause and cached by kind and text.
- The item preview covers names, lore, amount, durability, unbreakable, glint, rarity, stack size and enchantments. Attributes, tooltip flags, model data and persistent data are not previewed.
- A tab merges leniently and a section is sent only if its tab differs from the received snapshot, so unrelated parts of the item are never rewritten.
- The save message is checked against 30000 bytes before sending, because an oversized custom payload would be rejected by the game.
- Persistent data edits send changed entries plus explicitly removed keys, never "everything".

## License
All rights reserved.
