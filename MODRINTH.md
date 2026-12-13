# NBTManager

Client mod that lets server administrators edit an item's name, lore, enchantments, attributes and more in a graphical editor opened with a keyboard shortcut in the creative inventory.

## Features
- In creative mode, hover an item in your inventory and press Enter (rebindable in Controls) to open the editor
- Tabs for general properties, name and lore, enchantments, attributes, tooltip visibility and style, data entries, special items (potions, books, heads, compasses, fireworks, banners and more), equipment, food, spear components and the material of tools and armor
- Repair cost, dye color and armor trim in the General tab
- The Material tab changes a tool or an armor piece to another material (for example a wooden sword to an iron one) and keeps its name, enchantments and data; it appears only for items the server allows to change
- Food and equipment components can follow the item type, be custom or be removed; a food's use remainder is picked from your inventory
- Names and lore use MiniMessage markup, with a live preview rendered by the server
- The Lore tab holds the custom name and one multi-line box for the lore: Enter starts a new lore line, a tag such as `<red>` stays active on the following lines until it is closed, and an empty box removes the lore
- The Lore tab shows names and lore formatted by default: the tags are hidden and their effect (bold, colors, gradients and so on) is drawn right in the box, and you can type in it. The button right of Cancel switches to the view with the MiniMessage flags and back
- Enchantments and attributes are picked from a searchable list with translated names
- The Lore tab has quick buttons for bold, italic, underlined, strikethrough, obfuscated, gradient (opens a two-color gradient picker) and reset, and five buttons with your recent colors (each can be pinned in a settings screen). It also has buttons for markup: Flags inserts a tag (bold, gradient and others) at the cursor or around the selected text, Colors opens a color square with a hue map and inserts a color (or shadow color) tag, Symbols opens a table of Unicode symbols (by block or by name, arrow keys move the selection) that can be copied or inserted over the selection, Presets saves the selected text (or all of it) under a name and loads it back later
- With text selected, the bold, italic, underlined, strikethrough and obfuscated buttons switch the style off again when the whole selection already has it (the text around keeps it), and the reset button resets only the selection and keeps the formatting of the text after it
- Ctrl+Z undoes and Ctrl+Shift+Z (or Ctrl+Y) redoes a change of the name or the lore in the Lore tab, including changes made with the buttons; typing in a row counts as one step
- Tooltip options are shown with readable, translated names
- A preview of the edited item with its tooltip
- Save applies all changes at once and closes the editor; Cancel or Esc (pressed twice if there are unsaved changes) discards them
- When the server rejects a value, the reason is shown in your language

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
The `modifier` key used by versions before 1.1.0 is ignored and removed the next time the file is saved. If the file is damaged, the mod keeps a copy as `nbtmanager.json.broken` and starts with the defaults.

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
- **Save is rejected with a reason:** the server refused a value, for example an unknown enchantment or a level above the server limit. The reason is shown in your language.
- **A tag such as `<click:...>` is shown as text:** the server does not allow it; its administrator controls which tags are understood.

## License
All rights reserved.

## Русский

Клиентский мод, который позволяет администраторам сервера редактировать название, описание, зачарования, атрибуты и другие свойства предмета в графическом редакторе, открываемом сочетанием клавиш в инвентаре.

### Возможности
- В творческом режиме наведите курсор на предмет в инвентаре и нажмите Enter (клавишу можно сменить в настройках управления)
- Вкладки: общее, описание, зачарования, атрибуты, подсказка (в том числе стиль), записи данных, особые предметы (зелья, книги, головы, компасы, фейерверки, баннеры и другое), экипировка, еда, компоненты копья и материал инструментов и брони
- Стоимость ремонта, цвет окраски и отделка брони во вкладке «Общее»
- Вкладка «Материал» меняет материал инструмента или брони (например, деревянный меч на железный) и сохраняет название, зачарования и данные; она есть только у предметов, которые сервер разрешает менять
- Компоненты еды и экипировки могут следовать типу предмета, быть своими или быть убраны; остаток после использования выбирается из вашего инвентаря
- Названия и описание — разметка MiniMessage, предпросмотр рисует сервер
- Вкладка «Описание» содержит название и одно многострочное поле для описания: Enter начинает новую строку, тег вроде `<red>` действует на следующих строках, пока его не закроют, пустое поле убирает описание
- По умолчанию название и описание показаны отформатированными: теги скрыты, а их действие (жирный, цвета, градиенты и так далее) видно прямо в поле, и в нём можно печатать. Кнопка справа от «Отмена» переключает вид с флагами MiniMessage и обратно
- Зачарования и атрибуты выбираются из списка с поиском и переведёнными названиями
- Быстрые кнопки для жирного, курсива, подчёркивания, зачёркивания, скрытого текста, градиента (открывает выбор двух цветов) и сброса, а также пять кнопок с недавними цветами (каждый можно закрепить на экране настроек). Кнопки «Флаги» вставляют тег в позицию курсора или вокруг выделения, «Цвета» открывают квадрат цвета с полосой оттенков и вставляют тег цвета (или цвета тени), «Символы» открывают таблицу символов Unicode (по блокам или по названию, стрелки двигают выделение), которые можно скопировать или вставить поверх выделения, «Пресеты» сохраняют выделенный текст (или весь) под именем и загружают позже
- Если выделен текст, кнопки жирного, курсива, подчёркивания, зачёркивания и скрытого текста снимают стиль, когда он уже есть у всего выделения (вокруг стиль остаётся), а кнопка сброса сбрасывает только выделение и сохраняет форматирование текста после него
- Ctrl+Z отменяет, а Ctrl+Shift+Z (или Ctrl+Y) возвращает изменение названия или описания во вкладке «Описание», в том числе сделанное кнопками; набор текста подряд считается одним шагом
- Параметры подсказки показаны читаемыми переведёнными названиями
- Предпросмотр изменённого предмета с подсказкой
- «Сохранить» применяет все изменения и закрывает редактор; «Отмена» или Esc (дважды при несохранённых изменениях) отбрасывает их
- Если сервер отклонил значение, причина показывается на вашем языке

### Требования
- Minecraft 1.21.11, Fabric Loader, Fabric API
- На сервере нужен плагин NBTManagerPlugin и право редактировать предметы; редактирование работает только в творческом режиме. На других серверах мод ничего не делает, а сочетание клавиш остаётся игре.

### Установка
1. Установите Fabric Loader для Minecraft 1.21.11.
2. Поместите `NBTManager-<версия>.jar` и Fabric API в папку `mods`.

### Команды
| Команда | Описание |
|---|---|
| `/nbtm off` | Сразу выключить мод; нажатия клавиш больше не перехватываются |
| `/nbtm on` | Включить мод снова |
| `/nbtm status` | Показать, включён ли мод |

### Настройка
Файл: `config/nbtmanager.json`

| Ключ | Тип | По умолчанию | Диапазон | Описание |
|---|---|---|---|---|
| `enabled` | да/нет | `true` | `true`, `false` | Главный выключатель; его же меняют `/nbtm on` и `/nbtm off` |
| `presets` | список | пусто | до 64 записей | Сохранённые пресеты текста описания: `name` (до 32 символов) и `text` (до 4096); управляются в редакторе |
| `recentColors` | список чисел | пять `-1` | пять цветов `0`..`16777215`, `-1` — пусто | Недавние цвета вкладки «Описание» десятичным `0xRRGGBB`; управляются в редакторе |
| `pinnedColors` | список да/нет | пять `false` | пять флагов | Закреплённая ячейка недавнего цвета сохраняет цвет; управляется в редакторе |

Ключ `modifier` версий до 1.1.0 игнорируется и удаляется при следующем сохранении файла. Если файл повреждён, мод сохраняет копию как `nbtmanager.json.broken` и запускается с настройками по умолчанию.

### Управление
| Клавиша по умолчанию | Действие |
|---|---|
| `Enter` | Открыть редактор для предмета под курсором в творческом инвентаре (окно, открываемое клавишей инвентаря в творческом режиме) |

Клавишу можно сменить в «Настройки → Управление», категория NBTManager. Она работает только на ячейках вашего инвентаря и не работает на вкладке «Поиск». Зажатые модификаторы игнорируются, как у любой другой привязки.

**NBTEditor:** он использует Пробел (в том числе с Shift или Ctrl) и Delete в том же окне, поэтому не назначайте NBTManager на эти клавиши.

### Безопасность
Мод отправляет запросы редактора только на сервер, на котором вы играете, и только после нажатия сочетания клавиш. Он ничего не скачивает и не меняет файлы вне собственного конфига. Сервер повторно проверяет ваши права и каждое значение, поэтому мод не может дать вам лишних прав. `/nbtm off` отключает его в любой момент.

### Решение проблем
- **Ничего не происходит по клавише:** нужны серверный плагин, право редактировать предметы, творческий режим и предмет под курсором в вашем инвентаре (не на вкладке «Поиск»). Проверьте `/nbtm status` и клавишу в настройках управления.
- **Клавиша работает в других модах, но не здесь, или редактор не открывается рядом с NBTEditor:** NBTEditor перехватывает Пробел, Shift+Пробел, Ctrl+Пробел и Delete над предметом. Назначьте NBTManager другую клавишу.
- **«Предмет изменился»:** предмет изменился после открытия редактора; закройте его и откройте заново.
- **Сохранение отклонено с причиной:** сервер не принял значение, например неизвестное зачарование или уровень выше лимита сервера. Причина показывается на вашем языке.
- **Тег вроде `<click:...>` виден как текст:** сервер его не разрешает; набор понимаемых тегов задаёт администратор сервера.

### Лицензия
Все права защищены.
