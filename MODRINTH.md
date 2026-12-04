# NBTManager

Client mod that lets server administrators edit an item's name, lore, enchantments, attributes and more in a graphical editor opened with a keyboard shortcut in the creative inventory.

## Features
- In creative mode, hover an item in your inventory and press Enter (rebindable in Controls) to open the editor
- Tabs for general properties, name and lore, enchantments, attributes, tooltip visibility and data entries
- Names and lore use MiniMessage markup, with a live preview rendered by the server
- The Lore tab holds the custom name and one multi-line box for the lore: Enter starts a new lore line, a tag such as `<red>` stays active on the following lines until it is closed, and an empty box removes the lore
- The Lore tab shows names and lore formatted by default: the tags are hidden and their effect (bold, colors, gradients and so on) is drawn right in the box, and you can type in it. The button right of Cancel switches to the view with the MiniMessage flags and back
- Enchantments and attributes are picked from a searchable list with translated names
- The Lore tab has quick buttons for bold, italic, underlined, strikethrough, obfuscated, gradient (opens a two-color gradient picker) and reset, and five buttons with your recent colors (each can be pinned in a settings screen). It also has buttons for markup: Flags inserts a tag (bold, gradient and others) at the cursor or around the selected text, Colors opens a color square with a hue map and inserts a color (or shadow color) tag, Symbols opens a table of Unicode symbols (by block or by name, arrow keys move the selection) that can be copied or inserted over the selection, Presets saves the selected text (or all of it) under a name and loads it back later
- With text selected, the bold, italic, underlined, strikethrough and obfuscated buttons switch the style off again when the whole selection already has it (the text around keeps it), and the reset button resets only the selection and keeps the formatting of the text after it
- Ctrl+Z undoes and Ctrl+Shift+Z (or Ctrl+Y) redoes a change of the name or the lore in the Lore tab, including changes made with the buttons; typing in a row counts as one step
- Tooltip options are shown with readable, translated names
- A preview of the edited item with its tooltip
- Save applies all changes at once and closes the editor; Cancel (or Esc, twice if there are unsaved changes) discards them

## Requirements
- Minecraft 1.21.11, Fabric Loader, Fabric API
- The server needs the NBTManagerPlugin plugin and must give you the permission to edit items. Editing works only in creative mode. On other servers the mod does nothing and the shortcut is left to the game.

## Installation
1. Install Fabric Loader for Minecraft 1.21.11.
2. Put `NBTManager-<version>.jar` and Fabric API into the `mods` folder.

## Commands
| Command | Description |
|---|---|
| `/nbtm off` | Disable the mod immediately; key presses are never intercepted |
| `/nbtm on` | Enable the mod again |
| `/nbtm status` | Show whether the mod is enabled |

## Configuration
File: `config/nbtmanager.json`

| Key | Type | Default | Range | Description |
|---|---|---|---|---|
| `enabled` | boolean | `true` | `true`, `false` | Master switch, also set by `/nbtm on` and `/nbtm off` |
| `presets` | list | empty | up to 64 entries | Saved Lore text presets, each with `name` (up to 32 characters) and `text` (up to 4096); managed in the editor |
| `recentColors` | list of int | five `-1` | five colors `0`..`16777215`, `-1` = empty | Recent colors of the Lore tab as decimal `0xRRGGBB`; managed in the editor |
| `pinnedColors` | list of boolean | five `false` | five flags | A pinned recent color slot keeps its color; managed in the editor |

```json
{
  "enabled": true,
  "presets": [],
  "recentColors": [-1, -1, -1, -1, -1],
  "pinnedColors": [false, false, false, false, false]
}
```
The `modifier` key used by versions before 1.1.0 is ignored and removed the next time the file is saved.

## Controls
| Default key | Action |
|---|---|
| `Enter` | Open the editor for the item under the cursor in the creative inventory screen (the one opened with the inventory key in creative mode) |

The key can be changed in Options → Controls, category NBTManager. It works only on slots of your own inventory and not on the Search tab. Held modifiers are ignored, like for any other key binding.

**NBTEditor:** it uses Space (also with Shift or Ctrl) and Delete in the same screen, so do not bind NBTManager to those keys.

## Privacy and safety
The mod sends the editor's requests only to the server you are playing on and only after you press the shortcut. It downloads nothing and changes no files outside its own config. The server checks your permissions and every value again, so the mod cannot give you rights you do not have. `/nbtm off` turns it off at any time.

## Troubleshooting
- **Nothing happens on the key:** you need the server plugin, the permission to edit items, creative mode and an item under the cursor in your own inventory (not on the Search tab). Check `/nbtm status` and the key in Controls.
- **The key works in other mods but not here, or the editor never opens next to NBTEditor:** NBTEditor swallows Space, Shift+Space, Ctrl+Space and Delete over an item. Bind NBTManager to another key.
- **"The item changed":** the item changed after the editor opened; close the editor and open it again.
- **Save is rejected with a reason:** the server refused a value, for example an unknown enchantment or a level above the server limit.

## License
All rights reserved.

## Русский

Клиентский мод, который позволяет администраторам сервера редактировать название, описание, зачарования, атрибуты и другие свойства предмета в графическом редакторе, открываемом сочетанием клавиш в инвентаре.

### Возможности
- В творческом режиме наведите курсор на предмет в инвентаре и нажмите Enter (клавишу можно сменить в настройках управления)
- Вкладки: общее, описание, зачарования, атрибуты, подсказка и записи данных
- Названия и описание — разметка MiniMessage, предпросмотр рисует сервер
- Во вкладке «Описание» кнопки «Флаги», «Цвета» и «Пресеты» вставляют теги разметки в позицию курсора или вокруг выделенного текста и сохраняют и загружают пресеты
- Вкладка «Описание» содержит название и одно многострочное поле для описания: каждая строка поля — одна строка описания, пустое поле убирает описание
- Если выделен текст, кнопки жирного, курсива, подчёркивания, зачёркивания и скрытого текста снимают стиль, когда он уже есть у всего выделения (вокруг стиль остаётся), а кнопка сброса сбрасывает только выделение и сохраняет форматирование текста после него
- Ctrl+Z отменяет, а Ctrl+Shift+Z (или Ctrl+Y) возвращает изменение названия или описания во вкладке «Описание», в том числе сделанное кнопками; набор текста подряд считается одним шагом
- Предпросмотр изменённого предмета с подсказкой
- «Сохранить» применяет все изменения и закрывает редактор; «Отмена» или Esc (дважды при несохранённых изменениях) отбрасывает их

### Требования
- Minecraft 1.21.11, Fabric Loader, Fabric API
- На сервере нужен плагин NBTManagerPlugin и право редактировать предметы; редактирование работает только в творческом режиме. На других серверах мод ничего не делает.

### Установка
Установите Fabric Loader для Minecraft 1.21.11 и поместите `NBTManager-<версия>.jar` и Fabric API в папку `mods`.

### Команды
`/nbtm off` и `/nbtm on` выключают и включают мод, `/nbtm status` показывает состояние. Настройки лежат в `config/nbtmanager.json` (`enabled`, `presets`, `recentColors`, `pinnedColors`). Редактор не открывается на вкладке «Поиск». Клавиша по умолчанию Enter; не назначайте на Пробел и Delete: их перехватывает NBTEditor.

### Безопасность
Мод отправляет запросы только на ваш сервер и только после нажатия сочетания клавиш, ничего не скачивает. Права и значения повторно проверяет сервер. `/nbtm off` отключает мод в любой момент.
