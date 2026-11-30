# NBTManager

Client mod that lets server administrators edit an item's name, lore, enchantments, attributes and more in a graphical editor opened with a keyboard shortcut in the creative inventory.

## Features
- In creative mode, hover an item in your inventory and press Ctrl+Space to open the editor
- Tabs for general properties, lore, enchantments, attributes, tooltip visibility and data entries
- Names and lore use MiniMessage markup, with a live preview rendered by the server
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

```json
{
  "enabled": true
}
```
The `modifier` key used by versions before 1.1.0 is ignored and removed the next time the file is saved.

## Controls
| Keys | Action |
|---|---|
| `Ctrl` + `Space` | Open the editor for the item under the cursor in the creative inventory screen (the one opened with the inventory key in creative mode) |

The shortcut is fixed and does not appear in the Controls menu. It works only on slots of your own inventory and not on the Search tab; combinations with Alt or Shift are left to the game.

## Privacy and safety
The mod sends the editor's requests only to the server you are playing on and only after you press the shortcut. It downloads nothing and changes no files outside its own config. The server checks your permissions and every value again, so the mod cannot give you rights you do not have. `/nbtm off` turns it off at any time.

## Troubleshooting
- **Nothing happens on Ctrl+Space:** you need the server plugin, the permission to edit items, creative mode, an item under the cursor in your own inventory (not on the Search tab), and Ctrl held without Alt or Shift. Check `/nbtm status`.
- **Ctrl+Space is grabbed by the system:** some systems use it to switch the input language or method (macOS, IBus, fcitx). Disable that shortcut in the system settings.
- **"The item changed":** the item changed after the editor opened; close the editor and open it again.
- **Save is rejected with a reason:** the server refused a value, for example an unknown enchantment or a level above the server limit.

## License
All rights reserved.

## Русский

Клиентский мод, который позволяет администраторам сервера редактировать название, описание, зачарования, атрибуты и другие свойства предмета в графическом редакторе, открываемом сочетанием клавиш в инвентаре.

### Возможности
- В творческом режиме наведите курсор на предмет в инвентаре и нажмите Ctrl+Пробел
- Вкладки: общее, описание, зачарования, атрибуты, подсказка и записи данных
- Названия и описание — разметка MiniMessage, предпросмотр рисует сервер
- Предпросмотр изменённого предмета с подсказкой
- «Сохранить» применяет все изменения и закрывает редактор; «Отмена» или Esc (дважды при несохранённых изменениях) отбрасывает их

### Требования
- Minecraft 1.21.11, Fabric Loader, Fabric API
- На сервере нужен плагин NBTManagerPlugin и право редактировать предметы; редактирование работает только в творческом режиме. На других серверах мод ничего не делает.

### Установка
Установите Fabric Loader для Minecraft 1.21.11 и поместите `NBTManager-<версия>.jar` и Fabric API в папку `mods`.

### Команды
`/nbtm off` и `/nbtm on` выключают и включают мод, `/nbtm status` показывает состояние. Настройки лежат в `config/nbtmanager.json` (`enabled`). Редактор не открывается на вкладке «Поиск». Если система перехватывает Ctrl+Пробел (переключение раскладки), отключите это сочетание в настройках системы.

### Безопасность
Мод отправляет запросы только на ваш сервер и только после нажатия сочетания клавиш, ничего не скачивает. Права и значения повторно проверяет сервер. `/nbtm off` отключает мод в любой момент.
