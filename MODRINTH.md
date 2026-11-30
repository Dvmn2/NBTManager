# NBTManager

Client mod that lets server administrators edit an item's name, lore, enchantments, attributes and more in a graphical editor opened with a click in the inventory.

## Features
- Hold a modifier key (Alt by default) and left-click an item in your inventory to open the editor
- Tabs for general properties, lore, enchantments, attributes, tooltip visibility and data entries
- Names and lore use MiniMessage markup, with a live preview rendered by the server
- A preview of the edited item with its tooltip
- Save applies all changes at once and closes the editor; Cancel (or Esc, twice if there are unsaved changes) discards them

## Requirements
- Minecraft 1.21.11, Fabric Loader, Fabric API
- The server needs the NBTManagerPlugin plugin and must give you the permission to edit items. On other servers the mod does nothing and clicks behave as usual.

## Installation
1. Install Fabric Loader for Minecraft 1.21.11.
2. Put `NBTManager-<version>.jar` and Fabric API into the `mods` folder.

## Commands
| Command | Description |
|---|---|
| `/nbtm off` | Disable the mod immediately; clicks are never intercepted |
| `/nbtm on` | Enable the mod again |
| `/nbtm status` | Show whether the mod is enabled and the current modifier key |
| `/nbtm modifier <alt\|ctrl\|shift>` | Choose the key you hold while clicking |

## Configuration
File: `config/nbtmanager.json`

| Key | Type | Default | Range | Description |
|---|---|---|---|---|
| `enabled` | boolean | `true` | `true`, `false` | Master switch, also set by `/nbtm on` and `/nbtm off` |
| `modifier` | string | `"alt"` | `"alt"`, `"ctrl"`, `"shift"` | Key held together with the left mouse button |

```json
{
  "enabled": true,
  "modifier": "alt"
}
```

## Controls
Hold the modifier key and left-click an item in your inventory (the inventory screen opened with the inventory key). Only the modifier you configured is accepted; combinations with other modifiers are left to the game. Use `ctrl` or `shift` if your window manager grabs Alt+click.

## Privacy and safety
The mod sends the editor's requests only to the server you are playing on and only after you click. It downloads nothing and changes no files outside its own config. The server checks your permissions and every value again, so the mod cannot give you rights you do not have. `/nbtm off` turns it off at any time.

## Troubleshooting
- **Nothing happens on click:** you need the server plugin, the permission to edit items, and the configured modifier held exactly (for example Alt without Shift). Check `/nbtm status`.
- **Alt+click moves the game window:** run `/nbtm modifier ctrl` or `/nbtm modifier shift`.
- **"The item changed":** the item changed after the editor opened; close the editor and open it again.
- **Save is rejected with a reason:** the server refused a value, for example an unknown enchantment or a level above the server limit.

## License
All rights reserved.

## Русский

Клиентский мод, который позволяет администраторам сервера редактировать название, описание, зачарования, атрибуты и другие свойства предмета в графическом редакторе, открываемом кликом в инвентаре.

### Возможности
- Зажмите клавишу-модификатор (по умолчанию Alt) и кликните левой кнопкой по предмету в инвентаре
- Вкладки: общее, описание, зачарования, атрибуты, подсказка и записи данных
- Названия и описание — разметка MiniMessage, предпросмотр рисует сервер
- Предпросмотр изменённого предмета с подсказкой
- «Сохранить» применяет все изменения и закрывает редактор; «Отмена» или Esc (дважды при несохранённых изменениях) отбрасывает их

### Требования
- Minecraft 1.21.11, Fabric Loader, Fabric API
- На сервере нужен плагин NBTManagerPlugin и право редактировать предметы. На других серверах мод ничего не делает.

### Установка
Установите Fabric Loader для Minecraft 1.21.11 и поместите `NBTManager-<версия>.jar` и Fabric API в папку `mods`.

### Команды
`/nbtm off` и `/nbtm on` выключают и включают мод, `/nbtm status` показывает состояние, `/nbtm modifier <alt|ctrl|shift>` выбирает клавишу. Настройки лежат в `config/nbtmanager.json` (`enabled`, `modifier`).

### Безопасность
Мод отправляет запросы только на ваш сервер и только после клика, ничего не скачивает. Права и значения повторно проверяет сервер. `/nbtm off` отключает мод в любой момент.
