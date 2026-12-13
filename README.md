# NBTManager

Fabric client mod that opens an item editor on a key press (Enter by default) over an item in the creative inventory and
sends the edits to the server. Type: Fabric client mod. Companion server plugin: `NBTManagerPlugin`.

## Requirements

- Minecraft 1.21.11, Java 21, Fabric Loader 0.18.4 or newer, Fabric API 0.141.3+1.21.11 or newer
- Server plugin `NBTManagerPlugin` 3.1.0 (the mod does nothing on servers without it)

## Build and run

```bash
./gradlew build      # build/libs/NBTManager-<version>.jar
./gradlew runClient  # Minecraft 1.21.11 dev client
```

The Gradle wrapper is not committed; create it once with `gradle wrapper`. Versions of Yarn, Loader and Fabric API are
in `gradle.properties`.

## Architecture

```text
src/client/java/net/dvmn2/nbtmanager/client
├── NBTManagerClient          entry point: registers payloads, receivers, commands
├── NBTManagerConfig          config/nbtmanager.json
├── NBTManagerKeys            the "open editor" key binding
├── NBTManagerController      key handling and server message reactions
├── mixin/                    HandledScreenMixin, CreativeSlotAccessor, EditBoxWidgetAccessor, EditBoxAccessor,
│                             TextFieldWidgetAccessor
├── preset/                   PresetStore, RecentColorStore
├── network/                  payload records, ItemData, EditResult, EditProblem, NBTManagerProtocol
├── state/                    NBTManagerState (hello, pending open request)
├── command/                  /nbtm tree
└── gui/                      EditorScreen, PickerScreen, ColorPickerScreen, SlotPickerScreen, GradientScreen, RecentColorsScreen, SymbolsScreen,
                              PresetMenuScreen, PresetSaveScreen, ColorSelector, ColorSquareWidget, Hsv, HueSlider, ValueSlider,
                              RichTextBox, MarkupView, MarkupFlag, MarkupEditor, SelectionAccess, ItemPreview, RegistryIds, tab/*
```

| Class                      | Responsibility                                                                                                                  |
|----------------------------|---------------------------------------------------------------------------------------------------------------------------------|
| `HandledScreenMixin`       | injects at the head of `HandledScreen#keyPressed`, unwraps creative slots and passes the focused slot and key to the controller |
| `CreativeSlotAccessor`     | reads the player slot wrapped by the private `CreativeInventoryScreen$CreativeSlot`                                             |
| `NBTManagerKeys`           | registers the Controls key binding (default Enter) and matches key presses against it                                           |
| `NBTManagerController`     | decides whether a key press opens the editor; opens `EditorScreen` when the item arrives                                        |
| `EditorScreen`             | tabs, Save/Cancel, preview, unsaved-changes guard                                                                               |
| `EditorTab` and subclasses | one editor page each: draft, paged rows, lenient `merge`, strict `validate`                                                     |
| `RichTextBox` | the multi-line box of the Lore tab: draws the formatted reading (`MarkupView`) of the source, edits the visible text and maps every edit back to the source |
| `MarkupView` | reads MiniMessage source into the visible text, the style of every visible character and the position of each one in the source; understands colors, decorations, `gradient`, `rainbow`, `transition`, `reset`, `br`, and hides `font` and `shadow` |
| `EditProblem` | the reason of a rejected save; the id comes from the server, the text is translated here (`nbtmanager.problem.<name>`) |
| `PickerScreen`             | paged, searchable list of entries (enchantments, attributes, markup flags, presets) shown over the editor; optional delete       |
| `ColorPickerScreen`        | saturation/value square, hue slider drawn over the hue map, alpha slider and a hex field; returns a text or shadow color as a MiniMessage tag pair |
| `GradientScreen`           | two color choices (`ColorSelector` each, with recent color buttons) and a gradient bar between them; returns a `<gradient>` tag pair |
| `RecentColorsScreen`       | one row per recent color slot: color, hex field and pin switch; opened from the color and gradient screens                      |
| `SymbolsScreen`            | paged grid of Unicode symbols by block or by name search, arrow keys move the selection, with Copy and Insert; `SymbolCatalog` builds the data on a worker thread |
| `PresetMenuScreen`         | Save / Load choice of the preset flow; `PresetSaveScreen` asks for a name, loading uses `PickerScreen`                           |
| `PresetStore`              | saves, lists and deletes the presets stored in the config                                                                       |
| `RecentColorStore`         | the five recent colors and their pins in the config; a pinned slot is skipped when a color is remembered                        |
| `SelectionAccess`          | reads and sets the cursor and selection of text widgets; the only user of the three text accessors                              |
| `EditBoxWidgetAccessor`, `EditBoxAccessor`, `TextFieldWidgetAccessor` | expose the private cursor and selection of the multi-line box and the single-line field |
| `ItemPreview`              | builds the approximate preview stack from the client's item and the draft                                                       |
| `NBTManagerProtocol`       | protocol constants, safe decoding, collection limits                                                                            |

Threading: everything runs on the client thread. Receivers move to it with `context.client().execute(...)`.

Lifecycle: the entry point registers payload types, receivers, the disconnect hook, the commands and a stop hook that
waits for the last config write. `NBTManagerState` is cleared on disconnect.

## Public API

None.

## Protocol

Protocol version 7; the format of each message is in the Javadoc of the payload class.

| Channel                  | Direction | Protocol | Class                    |
|--------------------------|-----------|----------|--------------------------|
| `dvmn2:nbtm_hello`       | S2C       | 7        | `HelloPayload`           |
| `dvmn2:nbtm_open`        | C2S       | 7        | `OpenPayload`            |
| `dvmn2:nbtm_item`        | S2C       | 7        | `ItemPayload`            |
| `dvmn2:nbtm_save`        | C2S       | 7        | `SavePayload`            |
| `dvmn2:nbtm_result`      | S2C       | 7        | `ResultPayload`          |
| `dvmn2:nbtm_preview_req` | C2S       | 7        | `PreviewRequestPayload`  |
| `dvmn2:nbtm_preview_res` | S2C       | 7        | `PreviewResponsePayload` |

A message with another protocol number, or a malformed one, is drained and ignored; it never disconnects the client.
Server-bound payloads only implement encoding and client-bound payloads only decoding; the unused half of each codec
throws, because the game never calls it.

## Data and files

`config/nbtmanager.json` (written atomically, on a worker thread; the game waits for the last write when it exits):

```json
{
  "enabled": true,
  "presets": [
    { "name": "Rare", "text": "<gold><bold>Rare</bold></gold>" }
  ],
  "recentColors": [16711680, 255, -1, -1, -1],
  "pinnedColors": [false, true, false, false, false]
}
```

`presets` holds the Lore tab presets: at most 64, a name of up to 32 characters (unique ignoring case) and a text of
up to 4096 characters. On load, entries that break these rules are dropped.

`recentColors` holds the five recent color slots as decimal `0xRRGGBB` numbers, newest first, `-1` for an empty slot;
`pinnedColors` has one flag per slot. A pinned slot keeps its color and is skipped when a new color is remembered.
On load, the lists are cut or padded to five entries, invalid colors become `-1` and a pin on an empty slot is dropped.

A file that cannot be parsed is copied to `config/nbtmanager.json.broken` before the defaults are used, so the next write
does not destroy it. The `modifier` key of versions before 1.1.0 is ignored when reading and dropped on the next write. The key itself is
stored by the game in `options.txt`, not here. No cache and no downloads.

## Conventions and constraints

- The mixin is used because Fabric's screen keyboard event does not expose the hovered slot and its handler signature
  changed with `KeyInput` in 1.21.9. The injector is a few lines and calls the controller.
- The injector catches any failure, logs it once and switches the key hook off until the game restarts, because it runs
  for every key press in every container screen. The numbers of a `hello` message are brought into the ranges the editor
  can use before they are stored.
- The shortcut is a rebindable Controls key binding, default Enter, matched like every vanilla key binding: held
  modifiers are ignored. It is not Space because NBTEditor consumes Space with any modifier (Space, Shift+Space,
  Ctrl+Space) at the head of `CreativeInventoryScreen#keyPressed`, before the injector here runs, so no Space
  combination can coexist with it. NBTEditor's own keys are Space and Delete. The binding category key
  `key.category.nbtmanager.main` follows the vanilla pattern instead of the `nbtmanager.<name>` rule because the
  Controls screen requires it.
- `KeyBinding.Category` and `KeyBinding#matchesKey(KeyInput)` are Yarn names of 1.21.9+; check them after a mappings
  update.
- Key repeat is not distinguished from the first press: the screen API does not expose it. Repeats are absorbed by the
  pending-open guard in `NBTManagerState` until the editor opens.
- The editor opens only from the creative inventory screen and only on slots of the player's own inventory (not on
  crafting slots, containers, the survival inventory screen or the item lists of the creative tabs). The server
  additionally requires creative mode, so the screen check is only a convenience.
- On the creative inventory tab the hovered slot is a `CreativeSlot` wrapper numbered by screen handler id (hotbar
  36-44), while the hotbar row of the other tabs is numbered by inventory index. `CreativeSlotAccessor` unwraps the
  former, so the controller always sees the real slot and Bukkit's inventory index. The accessor field name `slot` is a
  Yarn name; check it after a mappings update.
- On the creative Search tab the screen hands key presses to the search box and does not reach the injector, so the key
  does nothing there.
- The text preview is rendered by the server (component JSON), because the client has no MiniMessage parser. Texts are
  requested after a 300 ms pause and cached by kind and text.
- The item preview covers names, lore, amount, durability, unbreakable, glint, rarity, stack size and enchantments.
  Attributes, tooltip flags, model data and persistent data are not previewed.
- The Special tab is built from the parts of the item that the server reports: a part is shown only when the item has it
  (potion, suspicious stew, written book, head, compass, goat horn, axolotl and tropical fish bucket, firework rocket
  and star, banner and shield). The tab is left out when the item has none, even for a player who may use it.
- The Equipment, Food and Weapon tabs edit data components that every item can carry, so they are always offered. Each
  component has three states (`ComponentMode`): the item type's default, custom and removed; the value rows appear
  only in the custom state. A snapshot always carries the component's values (or a freshly built component's), so
  switching to custom starts from them.
- The use remainder is chosen with `SlotPickerScreen`, a grid of the player's inventory. The item message lists the
  server's fingerprint of every other slot (`ItemPayload#slotFingerprints`); only those slots can be chosen, and a
  save names the slot and its fingerprint, never the item. The preview does not cover these four tabs; it shows the
  dye color and the armor trim of the General tab.
- The Material tab holds no table of item types. The Material section of the item message lists the types the server
  allows the item to become (`MaterialData#options`, weakest tier first); the tab shows one button per type and is left
  out when the list is empty, even for a player who may use it. A save sends only the chosen type, and the server checks
  it again. The preview follows the choice: `ItemPreview` copies the components onto a stack of the chosen type.
- The Lore tab holds the custom name and the lore. The lore is one multi-line box; an empty box means no lore, so a
  lore of a single blank line cannot be typed but is kept while the box is untouched. The custom name belongs to the
  Lore section of the wire format.
- The server joins the lore lines with `<br>`, parses them once and splits the result at the line breaks, so a tag
  opened on one line stays active on the next ones. The lore is previewed as one block (preview kind 3); the server
  answers with a JSON array holding one component per stored lore line, so the preview shows what will be stored.
- Cancel behaves like Esc: with unsaved changes the first press only shows a warning. A rejected save shows the reason
  the server gave; the server sends a reason id and its values (`EditProblem`), and the text is translated here, so it is
  in the player's own language.
- The formatted view hides only the tags `font` and `shadow`. `click`, `hover` and `insertion` are shown as text, because
  the server leaves them as text unless its `settings.allowed-tags` allows them; the server's preview is authoritative.
- A persistent data value is limited to 1024 bytes (checked in bytes, the field takes 1024 characters).
- Enchantment and attribute fields have a `...` button that opens `PickerScreen`. The editor keeps its drafts
  and rebuilds itself from them when the picker returns.
- Right of the Lore caption are seven square quick buttons (bold, italic, underlined, strikethrough, obfuscated,
  gradient, reset) and five recent color buttons. They act at once on the field edited last, like the picker
  results; the gradient button opens `GradientScreen`. A recent color is remembered when OK is pressed on the color
  or gradient screen (both gradient colors); the button under OK and Cancel opens `RecentColorsScreen`, where a slot
  can be set by hex and pinned. The letter on the gradient button is one fixed color because a single glyph cannot
  show a gradient. The quick buttons need about 245 px next to the caption.
- The Lore tab has Flags, Colors, Symbols and Presets buttons for the field that has focus (custom name or lore). The
  selection is captured when a button is pressed, because the pickers are separate screens and the editor rebuilds
  its widgets when they return; the cursor is then placed after the inserted text. Without a selection only the
  opening tag is inserted; with one, the selection is wrapped in an opening and a closing tag. `<reset>` and `<br>`
  have no closing tag and are inserted after the selection. In the custom name, line breaks of a loaded preset
  become spaces.
- `SymbolsScreen` lists the code points of the running JVM's Unicode data, without controls, format characters,
  separators, surrogates, private use and unassigned ones, grouped by Unicode block. `SymbolCatalog` builds the
  blocks and the lower-case names once on a worker thread and shares the immutable result (a failed build is logged and
  tried again the next time the screen opens); names of ideographs and
  Hangul syllables are not indexed because they are generated from the code. The font may have no glyph for a code
  point, which is then drawn as a box; this is not detected. Insert replaces the captured selection like a preset
  does, and `<` and `\` are inserted as `\<` and `\\` because the server parses the text as MiniMessage.
- With a selection, the bold, italic, underlined, strikethrough and obfuscated buttons (and the same entries of the
  Flags list) work as switches: when every visible character of the selection already has the decoration,
  `MarkupEditor` closes the tag in front of the selection, opens it again behind it and drops the tags of that
  decoration inside it; otherwise the selection is wrapped as before. The reset button with a selection writes
  `<reset>` in front of it, drops the tags inside it and opens again the tags that were open behind it, so the text
  after the selection keeps its look (a gradient starts anew there). When no visible text follows the selection
  nothing is opened again and the closing tags behind it are dropped, because they would show as text. Tags that
  enclose nothing are removed afterwards. `MarkupView` records the consumed tags (`TagSpan`) and the source of the
  tags still open to make this possible.
- The Lore tab keeps one history for the custom name and the lore: at most 200 steps, kept while the editor is
  open. Typed or deleted characters (one or two source characters per edit) in the same field join into one step
  while the pause between them is at most one second; every other edit, including a button, is a step of its own.
  `EditorScreen#keyPressed` offers keys to the active tab first, so Ctrl+Z (undo), Ctrl+Shift+Z and Ctrl+Y (redo;
  Cmd on macOS) work whichever widget has focus. After a step the tab is rebuilt and the cursor is put where the
  text changed.
- A color is inserted as `<#rrggbb>` ... `</#rrggbb>`. Text has no transparency in Minecraft, so alpha exists only
  for the shadow color, inserted as `<shadow:#rrggbbaa>` ... `</shadow>`; check this form against the server's
  Adventure version when it is updated.
- The text accessors read `EditBox#cursor`, `EditBox#selectionEnd`, `EditBoxWidget#editBox` and
  `TextFieldWidget#selectionEnd` (Yarn names): there is no public way to get the whole selection or to put the
  cursor at an absolute position. Check them after a mappings update.
- Tooltip flag names come from the server; the Tooltip tab translates them with `nbtmanager.flag.<name>` and falls back
  to the raw name for a flag without a translation.
- A tab merges leniently and a section is sent only if its tab differs from the received snapshot, so unrelated parts of
  the item are never rewritten.
- The save message is checked against 30000 bytes before sending, because an oversized custom payload would be rejected
  by the game.
- Persistent data edits send changed entries plus explicitly removed keys, never "everything".

## Tests

There are no automated tests in this project. The logic worth testing (`MarkupView`, `MarkupEditor`) depends on
Minecraft's `Style` class and needs a Loom test source set that sees the client classes; that setup is not part of this
project yet. The plugin has unit tests for the server side of the same ideas.

## License

All rights reserved.
