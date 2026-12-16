# Changelog

## 12.2

- Added left/right questbook placement
- Added description-colors settings with hex color picker
- Fixed details view icons, including effects, custom icons, and item components
- Added draggable list scrolling and fixed Complete button click handling
- Added check-quest exclamation indicators
- Fixed subcategory ordering
- Added `[name](https://example.com)` links in quest descriptions.
- Improved description expansion, scrolling, formatting escapes, and text effect consistency
- Added tag-based Observe support
- Fixed tag search results
- Kept description formatting controls focused and increased description limit
- Added config for slider with `new` and `classic` styles
- Added editable header, sub-category, read-more, pinned quest, toast, and formatting color configs
- Added `assets/boundless/gui_colors.json` as a texture-pack override for GUI colors
- Made quick-edit setting client and not server
- Added dropdowns to config paeg
- Fixed search-field click-through, sub-category borders, and quest-node tooltip layering.
- Fixed right-side questbook tabs being offset or hidden after mirroring.
- Fixed JEI ingredient-panel overlap while the right-side questbook is open.
- Fixed category display fields losing their ability to regain focus after editing.
- Fixed subcategory display fields not accepting text after losing focus.
- Fixed quest tree nodes outside the visible viewport receiving clicks or tooltips.

## 12.1

•
Added media preview and reject-icon removal button. Supports PNG, JPG/JPEG, and animated GIF; videos are not supported. src/main/java/net/revilodev/boundless/client/screen/QuestEditorScreen.java:168
•
Fixed quick-edit return refresh for standalone and inventory quest books. src/main/java/net/revilodev/boundless/client/screen/StandaloneQuestBookScreen.java:259
•
Fixed sub-category creation, navigation, defaults, icon selection, and removed sticky headings. src/main/java/net/revilodev/boundless/client/screen/QuestEditor.java:1209
•
Added quest-book panning, +/- zoom, = centering, automatic initial centering, and saved per-category views. src/main/java/net/revilodev/boundless/client/QuestTreeWidget.java:391
•
Centered quest-list icons and enabled item components, inventory NBT, emojis, effects, and custom icons on tree nodes. src/main/java/net/revilodev/boundless/client/editor/QuestEditorItemIcons.java:27

## 12

### Quest Trees

- Added Quest Trees, a new questing style that visually displays quests in a tree structure
- Added Quest Tree creation tools to the editor
- Added four node types and support for incompatible dependencies
- Added decorative and informative text or icons that can be resized and repositioned (right click dropdown)

### Translations

- Added multi-language quest support, allowing creators to translate quests into multiple languages

### Description Media

- Added support for custom images and videos in quest descriptions

### FTB Quests Importing

- Added the ability to import FTB Quests questlines and automatically convert them into Boundless Quest Trees where possible

### Asset Management

- Added a new Asset Manager for managing custom assets, emojis and backgrounds
- Added support for custom emojis in quests, preferably 10×10px

### GUI & Customisation

- Added redeemable markers to categories containing redeemable quests
- Added custom quest backgrounds, including tileable blocks or images and full images
- Added Quick Edit, allowing quests to be edited directly from the questbook when enabled
- Added expandable quest panels in the questbook and editor for easier Quest Tree viewing
- Added text formatting support for category, subcategory and quest titles
- Added new toggle element to replace placeholder toggles

### Settings

- Added client and server side setting filters
- Added a preferred language option
- Added toggles for sticky subcategory and description headers
- Added an option to enable or disable quest rejecting
- Added text colouring options for quest descriptions
- Added a Quick Debug option for additional Boundless event logging
- Added an expandable quest panel toggle
- Added an option to enable or disable creator-defined background themes

## Changed

- Overhauled the editor GUI with sidebar navigation and category-specific settings
- Made category pages scrollable using the mouse wheel
- Built in quests can now be edited and altered
- Made settings accessible without operator permissions, allowing players to access Discord links and client configuration options
- Changed locations and names of multiple assets (resource packs that alter the look of boundless may be affected)

## Fixed

- Fixed colour codes in settings not being editable
- Fixed `Minecraft:` incorrectly appearing before advancement identifiers
- Fixed incorrect emoji scaling
- Fixed quest description text formatting issues
- Fixed subcategories not persisting correctly
- Fixed the unsaved changes prompt not appearing and changes being discarded
- Fixed overlapping tooltips
- Fixed category tab switching issues
- Fixed many other more minor issues

11.2  - Emojis and Backups

Emojis

- Added 143 New custom emojis to boundless, they can be used in descriptions, and as icons for quests, categories and sub categories.

Editor

- Updated icon selector
    - Icons for quests, categories and subs now support effect icons and custom asset icons
    - Assets can be imported into the config/boundless/assets folder and be used as icons
    - Emojis and status effects can be used as icons in the new icons tab.
- ID is now no longer prompted for when creating elements in the editor, ids are automatically generated from the title, (this can be reverted in config)
- The last used category and sub category in a questpack will be remembered and used by default when creating the next quest to speed up quest creation.
- Backups
    - Backups are now per questpack can now be viewed in the questpacks option settings, displaying the 5 most recent
    - Backups can now easily be rolled back to previous versions.

Fixes

- .upload files preventing disabling of packs
- .upload files causing issues with performance
- pack syncing across clients
- .upload being treated as questpacks
- zero questpacks enabled causing severe fps drops
- fixed the built in pack affecting other packs under /boundless
- fixed large packs causing client freezes
- large syncing requests on the main client render thread
- added limits to questpack upload sizes
- safer client and server quest caching, loading and parsing
- split client and server cache attempts
- added rate limited warning for failed pack loading and parsing
- fixed mod dependency config
- GUI rendering issues
- aura and boundless panels overlapping
- switching from collect to submit would reset the count
- clicking between count text boxes would leave the previous selected

Configs

- backup interval : 1m, 5m, 10m, 30m, off
- Quest Ids: enable / disable the new auto ids.
- Expand quest pa

Quest Trees are coming along, taking a little longer than expected, Update 12 will add the new quest tree questpack type along with some other changes, this update addresses mostly issues found while developing this update, and as a bonus the emojis and improved backups are being released earlier.

11.1

Multiplayer stability

- Fixed multiplayer clients repeatedly reloading local quest packs on the render thread. Remote server quest data is now retained after synchronization, eliminating recurring client hitches and quest packs disappearing after the quest book closes
- Restored bounded server quest evaluation and removed duplicate full-pack scans during player login, respawn, dimension changes, and player synchronization
- Added development-mode config for quest loading, evaluation, player login, packet sizes, progress sync, client quest parsing, and slow quest-panel rendering
- Kept server-authoritative quest-pack overrides from being overwritten by a connected client.

Editor

- Fixed upload/save so a failed rename restores the previous name
- Reject pack names that start with `.` or use temporary suffixes such as `.upload`, `.tmp`, or `.temp`

**Settings**

- Changed widget text color and description text color controls from cycling buttons to editable hex text fields

Update 11

Multi-select

- added a multi-item option for submit, collect and kill quests
    - browser now supports selecting multiple items for a single completion
    - this will allow any count of the selected to be used for completion
- added multi-item option for item rewards
    - this will drop a random selection of selected items

New Conditions:

- Observe - look at a block or mob
- Check mark - the complete button is enabled with a understand state, then a complete state, where conditions can then be met
- Biome - visit a biome
- Dimension - visit a dimension

- Structure - visit a structure

New Rewards:

- Toast - define a custom toast
- Advancement - grant an advancement as a reward

Category dependencies

- Quests are now supported as a category dependency, New UI element to signify this in the description

Backups

- We are addressing an issue caused in the previous version with snapshotted backups
    - Up to 5 of the most recent snapshots of your questpack will be saved as backups in order to prevent loss of work in the future

Configs

- Description
    - Text Wrap - Text wrapping on / off
    - Text alignment - left, right, center, adjust

Fixes

- Fixed issues caused by joining clients on LAN and server
- Fps being reduced significantly in the editor
- The item Tags page tanking FPS
- New questpacks using a legacy page.
- Performance increases with questpacks with over 500 quests
- secondary client fps dropping on dedicated servers

Removed

- Toast command, as its configurable in settings

10.1

Fixed

- Editor Textboxes
- Editor Dropdowns overlapping
- category order in editor
- browser text positioning
- tooltip text positioning
- Dropdowns not scrolling with the GUI
- Description box cursor repositioning text
- LevelUP option appearing without LevelUP mod installed
- LevelUP level / points counts not saving
- Tab texture being scaled incorrectly
- .upload questpack bug

Updated Spanish translations

- For Spain, Mexico and Argentina
    - Thank you @

Added

- Tag group tab in the browser for items
- description highlight color code, adds a shiny effect to text.
- Undo and Redo action to the description box.
- LevelUP points / levels as a reward type

10.0.1

Fixed

- Item count field
- Item Component issues
- Completion GUI for multi line inputs
- Discard changes pop up now shows for element creation
- LevelUP field now uses a dropdown for points / levels
- New quests now save as intended

Update 10

Quest Editor is out of beta

- Removed beta text
- Improved quest and category loading times (categories with 100+ quests load up to 10s faster, almost instant)
- Improved server support and stability
- Item components now work as intended
    - Updated GUI to make component strings manageable
    - Item browser from the inventory now full copies component data
- Unsaved changes confirmation popup with save and discard options.

Browsers

- Mob browser now uses spawn eggs instead of mob models
- Browsers now have a proper, vanilla like texture

GUI

- Most Buttons now use proper icons including
    - Search
    - Discord
    - Quest editor
    - Config
- Added a new Hold to delete feature
    - when pressing the delete button, player will be prompted to hold down the delete button for 2s in order to delete safely
- New back button element outside of the panel in settings GUIs
- New Plus button element for creating entries in editor GUIs
- Added hover states to buttons

Config page

- Reorganized and cleaned up config GUI
    - Split configs into 3 sections and added tab for:
        - All
        - Style
        - UI
        - Features
    - Repositioned discord button
    - Removed “Save” button, configs save automatically
- Added “Reset to default” option for all and each individual config type.
    - Uses the Hold to delete fail safe feature
- Renamed configs
    - Hide quest widget icons -> Disable Widget Icons
    - Enable description colors -> Text coloring
    - Hide category header -> Display Headers
    - Pinned quest position -> Pinned GUI
    - Hide Quest book in inventory -> Inventory Questbook
    - Quest book inventory button position -> Book GUI position
    - Centre inventory with quest panel -> Centre Quest UI
    - Disable categories -> Categories (enabled / disabled)
    - Enable quest search -> Search Widget Enable quest toasts -> Quest Toasts
    - Disable quest pinning -> Quest pinning
    - Enable quest scrolls -> Quest scrolls
    - Disable quest book -> Quest book

Added Configs:

- Text Scale
    - Applies to title, description and tasks in the quest GUI
    - Ranges from 0.5x - 1x
- Icon Scale
    - Applies to widget icons and detail view icons
    - Ranges from 0.5 - 1x

Localization:

- Added Russian

Update 9.1

Fixed

- Index reordering feature deleting quests
- export button element
- Incompatible quests can now be deleted
- new questpacks still generating a mcmeta file
- new questpacks still generating a data file path
- tabs element hover state scale
- recipe book being hidden when quest book open

Localisations

- Added support for Spanish languages (Spain, Mexico and Argentina)

Configs

- Questbook position - beside recipe book / above offhand slot
- Centre quest panel and inventory - enable / disable
    - option to disable inventory shifting when panel open

Update 9

**Important!**

- The converter tool for converting pre-Update 8, resource / datapack questpacks has been removed, downgrade to update 7 to upgrade your questpack
- Resourcepack and datapack support has been dropped in favor of the new system
- Questpacks now use a single json file instead of one per entry

Localisation

- Most text instances that were hard coded can now be translated, if you would like to contribute a language, please reach out.

**Editor ——————**

Single file jsons

- Quests, categories and subs each have a single json file, instead of 1 per entry
    - The staging system is gone, 0 loading times, instant updates
    - cleaner format, much easier to manage directories

Dropdown menus

- The Completion / reward types have been converted into dropdown menus
- Category and sub category have been converted to dropdown menus
    - sub category only displays options linked to its category
- category ID in sub-category editor is now a dropdown with valid options

Browsers

- Added an item browser for, collect, submit and reward item fields
- Added a mob browser for kill quests
- Added a effect browser for effect quests

Questpacks

- removed namespace field and text
- added icon option

Invalid Fields

- Invalid fields are now easier to notice, and provide more feedback

Required fields

- ID, Name, and catageory are required fields for a quest to be created

Fixed

- Sub category ordering
- added missing hover textures to some buttons
- added tooltip for duplicate and delete buttons
- collect quest progress no longer forgets a discarded item when a new item is picked up
- search bar disapearing on click
- multiple quests can no longer have the same id
- fixed false invalid fields

Deprecated / removed

- Resource / data pack loader, exporter, creator and support
- Legacy Json remapping system
- resource / data pack to questpack Converter
- Save stager

Update 8

**Important!**

How Quests are stored is changing in this update, after this version, data / resource quest packs will no longer be supported!

How can i convert my quest pack to the new format?

- In the editor, right click your quest pack, in the quest packs settings there will be an option to Convert the pack

How will quests work on servers?

- No more datapack required, the mod stores the quest data

Why is this change being made?

- Boundless had a small scope in the beginning, and json files where the easiest way to create and store quests before the editor
- This change is being made because resource packs / data packs have many problems, most notably they cause issues on servers, which this new method will resolve
- As the mod continues to grow, quests being stored in resource pack format no longer makes any sense
- Faster loading times

How can i share Quest packs?

- Quest packs can be exported and imported in the editor, export by right clicking a quest pack and clicking export

**Editor**

- Removed Old disable questpack option from the config menu
- Removed Undo and Redo Options from the description field
- Added Bold and Italic options to the description field
- Fixed alignment issues with quests
- Removed the Index field, add arrows to control quest order
- Cleaned up “saved” and “unsaved” GUI
- Added notifiers for clarity on changes made
    - New Saved notifier for quests
    - New action needed notifier
- New dependency field functionality
    - Functions as a per line UI, like the completion / rewards UI
    - Added a new lock toggle with 2 states
        - "quest is locked until dependency completed"
        - "Quest is locked after dependency completed “
- Per Quest / Per Category auto complete flag

**Completion**

- New Text field completion quest

**Config**

- added config options for quest toasts

**GUI**

- Cleaned up Details panel GUI element
- Lots of smaller GUI fixes and clean ups

**JEI**

- added JEI recipe support, when clicking an item in a quest description, JEI will pull up relevant information on how to obtain / craft this item

**Multiplayer**

- Updated multiple protocols to prevent cheating and reward spoofing

**Operator**

- /boundless questpack enable <id>
- /boundless questpack disable <id>
- /boundless questpack list
- /boundless complete <id> (this command now completes the quest without redeeming it)
- /boundless redeem <id> (redeems a or all quests)

Update 7.1 for 1.21.1

**Editor**

- Added the ability to disable any quest pack in the editor, including built in quests
- GUI changes
    - Create new buttons have been moved out of the list into proper buttons
    - Category, subs and quests have been moved from the list into tabs (one less screen)
    - Options like repeatable, optional and hidden have been moved under a flags section
    - Quests are now ordered in their categories and subs under collapsible menus
- Added the ability to export questpacks as datapacks (for server use)
- Added Quest pack settings, change name, icon, description

**GUI**

- Fixed headers not slicing correctly
    - added a 22char limit for category titles
- 26char limit for sub category titles
- Category pages
    - More than 5 categories can be added now, after 5 categories, they will appear on the next tab over

**Config**

- Display filters as
    - hidden (disables filters)
    - buttons (legacy button gui)
    - tabs (new tab GUI)
- Disable description colors
    - disable colored text in the description. (if its hard to read)

**LevelUP compatibility**

- Compatible with the LevelUP mod, can now check for players level for completion condition

**Other**

- Stability and performance improvements
- Fixed 5 major validation issues that may fix issues related to quest redeeming
- legacy functionality removal

Update 7 for 1.21.1

**Quest**

- XP level submission task
    - Submit either points or levels
- Repeatable quests
    - An option defined in the editor
- Quest sharing
    - Once a quest is completed a scroll icon in the top right corner will create a scroll for that quest
    - gifting this scroll will allow another player to unlock the quest
    - Quest can only be redeemed if dependencies for that quest have been met
    - 1 scroll can be gifted per quest
- Loot table reward
    - Creators can define a loot table as a reward for players
- Hidden under dependency quests
    - if the dependency is yet to be completed this quest will be hidden
    - optional in the editor

**Config/Options**

- Auto Quest redeeming
    - Automatically redeem quests and rewards
- Enable/Disable search bar
    - config to add a search bar to the GUI
- Enable/Disabled quest sharing
    - config to enable or disable sharing quests

**Commands**

- commands now accept a player input

**GUI**

- Optional Search bar in the quest list
- New Tooltips for certain buttons

**Update 6.2, 6.3, 6.4, 7 for 1.20.1**

- Up to date with the 1.21.1 version

Update 6.4

Editor

- Updated Autofill functionality
- Added a remove text field button
- Removed function reward (use command reward)
- New quests no longer pre-fill boxes

GUI

- New category header
- Updated filter toggles UI
- Fixed padding
- First category is always auto selected on open
- Updated Suggestion box UI, better results

Config

- Updated Config UI
- New configs:
    - Hide Category headers
    - Hide Filter toggles
    - Hide Quest Icon in UI
    - Disable quest pinning
    - Disable quest book
    - Disable Categories

Fixes

- Filter toggle options are now remembered when leaving the UI
- Lots of misc bug features, redundant code, optimizations ect behind the scenes

Update 6.3

Editor

- New light blue color format in description
- Removed white color format -> Default

Completion and reward feild

- Removed Json fields -> New per line input

Suggest boxes

- white outline
- scroll bar
- smaller text, more compact
- improved logic

Update 6.2

Editor

- Save staging, Changes are now staged and applied when leaving the editor
- Quest list order is now indexed
- New "Unsaved Changes" warning
- New Saved and Not Saved notifier
- Text formatting
    - 8 color options
    -
- redo and undo buttons for the description
- added an "Are you sure?", state to the reject button

fixed

- pack version being too new
- pack.png not being applied

Update 6.1

Editor

- Quest packs now auto apply after creation
- Category/sub-category/dependency ID fields now validate live against existing IDs in the pack.
    - Invalid IDs render red with an invalid tooltip
- Auto suggestions for Categories, subs and dependencies
- Caps in ID fields are auto lowered, and spaces are replaced with "-"
- Json fields become red when invalid
- Categories and sub-categories can now be deleted / duplicated
- added an "Are you sure?", state to the delete button

GUI

- Filter bar buttons now have a hovered state

Fixed

- Quest packs not being zipped properly and not applying
- Debug text stays on screen longer after a reload to stay readable

Update 6

Added the quest editor beta

- create manage and edit quest packs
- Multiple debug prompts
- Quest icon auto fill
- improved json layout
- Json editor and creator
- New settings icon

Added the Config settings

- Config settings can now be customised from the quest book

Added settings button

- new settings button to access config and editor available to operators

# Boundless: Quests | Update 5 for 1.21.1

- Sub Categories
- Added Sub categories for quests
- Key Bind
- New quest book key-bind
- Fixed
- Quests not being redeemed on most servers
- Fixed Text scaling, overlapping and spacing issues
- Changes
- Increased the scrollable area in the details panel, header and bottom bar are now smaller
- Refined Quest list GUI, gap between text and icon is smaller, cut off is now more accurate
- Tweaked the quest widget textures and notifiers
- The quest book can now be crafted
- Config
- Spawn with quest book
- Hide quest toggle in inventory

# Boundless: Quests | Update 4.3 for 1.21.1

Fixed

- Fixed an issue where if there were too many quests in a pack the world wouldn't load
- Removed the log output for the example.json quest, it is now blacklisted instead of intentionally invalid
- Updated command output lines to be more clear

---

# Boundless: Quests | Update 4.1 - 4.3 for 1.20.1

For creators:

- Updated command reward type, you can now define a title and an icon
  "commands": [{ "command": "give @s minecraft:apple", "icon": "namespace:item", "title": "" }],
- New function reward type
  "functions": [{ "function": "function_example:test", "icon": "namespace:item", "title": "" }],

Categories:

- Removed "All" Tab

UI:

- Updated pin quest icon

Server

- Quest redeeming and handling now works on servers
- Quest Data now saves when leaving and re-joining the server on all clients
- Fixed a vulnerability that could've been used to exploit quest rewards

Quest Pinning

- Pin up to 3 quests to your HUD
- New pin button in the quest book

Fixed

- Submission Quests not taking items
- A few built In quests
- UI issues
- Fixed an issue where if there where too many quests in a pack the world wouldn't load
- Removed the log output for the example.json quest, it is now blacklisted instead of intentionally invalid
- Updated command output lines to be more clear

Config:

- Added the option to move the pinned quests hud to all 4 corners of the screen

---

# Boundless: Quests | Update 4.2 for 1.21.1

For creators:

- Updated command reward type, you can now define a title and an icon
  "commands": [{ "command": "give @s minecraft:apple", "icon": "namespace:item", "title": "" }],
- New function reward type
  "functions": [{ "function": "function_example:test", "icon": "namespace:item", "title": "" }],

Categories:

- Removed "All" Tab

UI:

- Updated pin quest icon

---

# Boundless: Quests | Update 4.1 for 1.21.1

Server

- Quest redeeming and handling now works on servers
- Quest Data now saves when leaving and re-joining the server on all clients
- Fixed a vulnerability that could've been used to exploit quest rewards

Quest Pinning

- Pin up to 3 quests to your HUD
- New pin button in the quest book

Fixed

- Submission Quests not taking items
- A few built In quests
- UI issues

Config:

- Added the option to move the pinned quests hud to all 4 corners of the screen

# Boundless: Quests | Update 4 for 1.21.1

- *For Creators: **
- New Experience reward
    - The syntax for this reward is:

---

"reward": {
"exp": "points",
"count": 45
}

or

## "reward": {
"exp": "levels",
"count": 5
}

**Updated Multi-Task Syntax**

"completion": {
"complete": [
{ "collect": "namespace:item", "count": 0 },
{ "submit": "namespace:item", "count": 0 },
{ "kill": "namespace:entity", "count": 0 },
{ "achieve": "namespace:advancement" },
{ "effect": "namespace:effect" }
]
},

---

- Data packs
    - Quest packs can now be loaded through data packs, useful for servers
- Resource packs
    - Updated Resource pack system to load quests effortlessly
    - Quests now load when the game loads, instead of when the world loads
- *Quests: **
- Collection Quests no longer require the item to be in the inventory to redeem
- Quests no longer count over the required amount
- Updated built in quests

**Textures:**

- Updated Quest Book Textures both item and inventory

**Server:**

- Quests are now stored client side, handled server side
- Complete overhaul of how quests are tracked
- Improved performance less packets

**GUI:**

- Added Notifier icons for redeemable, rejected and completed quests
- Added filters for locked, completed and rejected quests to be either shown or hidden
- Updated widget notifiers to appear in the centre
- Updated the details panel GUI, header now sticks, nav bar is lower
- Added a "Read more" function for longer descriptions

**Commands:**

- /boundless complete <id>, now shows a list of quest ids to complete
- /boundless complete all, completes all quests
- /boundless reset <id>, resets a single quest
- /boundless reset all, resets all quest progress
- /boundless toast disable, lets you disable toasts
- /boundless reload, now triggers when resource packs are updated

**bug fixes:**

- fixed an issue where other players on a server could not redeem rewards
- Fixed an issue where advancement quests were not being tracked
- Fixed a GUI issue where the title would repeat for every entry
- Fixed an issue where toasts would trigger repeatedly

Boundless Quests

**For Creators:**
Below is the new Example.json class for this update
