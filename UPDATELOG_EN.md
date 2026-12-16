# Changelog

## [3.3.0] - Current

- Adjusted: compatibility with Project Zomboid 42.23; removed the Connect-time grant feature, which no longer works in this version.
- Adjusted: removed the Fishing-rod spawn item option, which no longer works in this version.
- Adjusted: removed Corpse spawn, Worn spawn, Trap spawn and their multi-item spawn list. The Loot page retains Unbox spawn and Ammo farming.
- Adjusted: removed the Swap feature, which no longer works in this version.
- Adjusted: removed the Temp Weapon feature.
- Adjusted: file consistency checks during installation and startup are relaxed, so a game update no longer blocks them.
- Fixed: a false missing-signature report during installation could prevent installation from continuing.
- Adjusted: file signature checks during installation are removed, so installation is no longer blocked by them.
- Fixed: several interfaces and mods no longer repeatedly report errors after entering the game.
- Fixed: the Show items checkbox on the map page and the Items minimap button no longer change with the Tracking tab; they always control the item marker layer.
- Fixed: after full-vehicle auto repair stopped mid-way, re-checking could keep reporting an unconfirmed result and stay unusable; now only that unconfirmed part is skipped, and other parts and other vehicles can continue.

- Build: version bumped to 3.3.0.

## [3.2.9] - Previous version

- Adjusted: slightly smaller minimap markers; world-map marker sizes and tracking range are unchanged.

- Improved: 360-degree vision takes less work to display without changing its range or update frequency.

- Improved: tracking lines take less work to draw when there are many matches. Lines still prioritize the nearest targets, and minimap markers are unchanged.

- Fixed: some vehicles showed no power, top speed or fluid info. A vehicle with missing parts could cut the whole display pass short, hiding other nearby vehicles as well and making the labels come and go while walking around.

- Fixed: burnt or smashed vehicles no longer appear in vehicle info, the vehicle radar, or the minimap vehicle markers.

- Added: a **Vehicles** mode in Tracking lists every model from the base game and loaded mods; paint jobs of the same model share one row, and a model can be saved to the list even when none are nearby. Lists, floors and display toggles work the same way as in Items mode.

- Added: Item Radar is now Tracking, with separate Items and Furniture tabs, lists, and floor settings. Furniture tracking finds nearby moveable furniture already in place.

- Improved: furniture tracking now also works in multiplayer, with the same controls as in single-player.

- Improved: Tracking and Items (SP) put search above the results and actions below. Tracking help appears only under **Help**, with each feature on a separate line; the footer shows live status. The user confirmed the Tracking layout in game.

- Fixed: changing the startup memory setting after installation no longer prevents the game from launching.

- Fixed: Unbox spawn no longer omits the selected item when unpacking a bundle. Known binding materials are returned unchanged; ordinary rope is used when the original material is unknown. The user confirmed both item output and rope return in game.

- Added: the Survival page offers remembered 1x/2x/3x movement presets for normal walking, running and sprinting, while special actions keep their original speed.

- Improved: endurance, fatigue, thirst, stress, boredom and unhappiness can be restored by one-click eating of ordinary safe food, preferring held food and serving small portions. Cancelling does not consume food, and leftover food keeps its own values.

- Improved: removed the food-recovery debug logging so the game log no longer fills with progress lines.

- Build: version bumped to 3.2.9.

## [3.2.8]

- Changed: Gather now pulls zombies onto one tile 4 tiles ahead of your facing direction instead of scattering them around you; their own collision then pushes them apart.

- Improved: updated item radar descriptions and messages in Chinese, English and Russian to clarify floor ranges, list tracking, display toggles and how to retry after a failed scan.

- Fixed: item radar could retain old markers after items were picked up or transferred. Previously found locations are rechecked first; failed or timed-out searches now withdraw old markers and can be retried by enabling a display again.

- Fixed: reopening map markers or ESP after editing a paused watch list now uses the current list. Clearing the list can immediately resume searching the current selection.

- Changed: the item radar no longer has a separate "Track list" checkbox; enabling map markers or ESP lines now tracks every item in the list, and an empty list falls back to the selected item or the whole filtered list.

- Improved: item radar has a new layer-range button cycling through All floors / This floor ±2 / This floor only; the choice is remembered (default All floors), and only affected positions are updated after movement or container changes.

- Improved: item radar floor names are now absolute (for example "Floor 3" or "Basement 2") and no longer change when you walk up or down; searches show progress, and a failure or timeout is no longer reported as "no items found".

- Fixed: item tracking retains search-result messages when only map markers or world lines are enabled, instead of clearing the message or leaving it at the tracking prompt.

- Fixed: starting, finishing and cancelling fast-move (through walls). Synchronization failures stop the task and show a warning, disappearing players or disconnections do not retain an old task, and cancelling does not freeze ordinary walking. Regular fast-move and vehicle teleport features remain unchanged. The user confirmed wall-crossing works on their private server.

- Changed: Headshot only for firearms now applies headshot damage to your shots against zombies and prevents hits from randomly dealing no damage, without also enabling Never miss. Armor, obstructions and range still apply; one-shot kills are not guaranteed.

- Improved: item radar refreshes sooner after movement, picking up items or container changes, rechecks after tracking is resumed, and does not mix old results into a new target selection. In-game behavior confirmed by the user.

- Improved: minimap and map-panel markers follow the visible area more accurately, newly available vehicles appear sooner, and route drawing is simpler. Auto-centering, drag/zoom, teleport and navigation options remain unchanged; the user has confirmed the minimap features work in-game.

- Added: a Generator module on the Survival page with Fill fuel and Repair to full, affecting generators on the same floor within eight tiles. No items are consumed and generators are not automatically switched on or off. Confirmed working by the user on their private server.

- Added: vehicle ESP now shows fuel, battery and engine condition; missing or unreadable values are omitted.

- Added: the item radar supports ticking several items and adding them to a list, viewing and removing entries in the List window; "Track list" marks only the listed types, and the list persists across restarts.

- Improved: auto-repair restores each eligible part to condition 95; the engine, fuel tank, trunk, glove box and lightbar are excluded. Each step waits for the server result before continuing, and the job stops instead of resending when a result cannot be confirmed. Cancelling or leaving the vehicle does not keep processing in the background.


- Changed: rolled back ammunition changes that failed in-game checks. Unlimited ammo and Increase Fire Rate are deprecated and removed from the panel. The ammo-farming panel is now the nested-bag magazine farm only (multiplayer; hold an empty magazine-fed firearm and place a loaded matching magazine inside an unequipped bag/toolbox in your main inventory); the single-player auto-farm / set-ammo controls and the one-shot test entry were removed. 90% Critical Chance remains independent.

- Changed: "Increase Critical Chance" is now "90% Critical Chance" for your ordinary weapon attacks against zombies, preserving shoves, unarmed attacks and special weapon rules. "Increase Fire Rate" no longer grants an extra critical-chance boost.

- Fixed: long hint text on the Build page could run past the panel edge; it now wraps and keeps a right margin.

- Fixed: some Chinese hints and vehicle descriptions could display with missing characters; they now use fully displayable wording.

- Improved: the auto-repair and engine-start descriptions now match current behavior (no items needed, success depends on skill, any car key starts the engine).

- Improved: auto-repair now shows the part being repaired, its current condition and success chance; on failures it shows the remaining condition and the retry attempt, and retries are faster.

- Improved: auto-repair now covers the whole vehicle except the engine - no mechanics skill and no items are required; it continues part by part and skips parts that cannot be repaired.

- Improved: removed the duplicate "start with any key (auto)" entry from the vehicle page; the single-shot and auto-retry entries remain, so there are no longer three equivalent controls.

- Fixed: vehicle teleport now asks you to start the engine first, and refuses a vehicle with a trailer immediately instead of showing distance and hop counts first.

- Build: version bumped to 3.2.8 (covers fixes and adjustments since 42.22.2).

## [3.2.7]

- Fixed: auto-repair on b42.22 now only targets the lightbar; other parts are no longer retried with failure logs. Renamed to "Auto-repair lightbar".

- Fixed: vehicle teleport repeatedly reporting a failed write and refusing further teleports after a bad landing; recovery is now confirmed and released, with separate messages for pending recovery, recovery timeout and a real write failure.

- Fixed: vehicle engines only appearing started on the client on multiplayer servers; any car key in the backpack can now complete an ignition the server accepts (fuel, battery and engine condition still apply).

- Improved: the vehicle page options are now labelled "start with any key" and no longer show a locally faked hotwire state.

- Improved: removed the old "Type 8 / Type 12" labels from the information page; anti-cheat enabled/disabled display now matches the game setting, so a disabled check no longer appears enabled.

- Fixed: premature arrival messages and inconsistent vehicle positions after aborted teleports; vehicle reset now reports landing checks and cancellation (pending in-game verification).

- Fixed: "vehicle teleport" aborting immediately and leaving the vehicle where it was.

- Improved: launch session folders are capped at the three most recent and are also cleaned up on uninstall, so they no longer accumulate on disk.

- Fixed: "worn spawn" not completing on multiplayer servers, leaving the item neither worn nor dropped; success is now reported only after the drop is confirmed, and failures clean up temporary state and restore weight.

- Improved: the installer file is removed after a successful install; running the install script again uninstalls; only one temporary folder is kept.

- Improved: simpler installation and removal; the highest version is used when several installers are present.

- Fixed: the 42.22.2 installer reporting an unrecognized launch file and failing to install.

- Improved: local path configuration, automatic test-environment preparation and clearer build configuration errors.

- Improved: smaller installation package, clearer missing-environment messages and upgrades from older installations.

- Improved: startup, offline installation and removal for 42.22.2, preserving user settings, saves and logs.
- Fixed: reporting loading complete before the project was ready.
- Added: a launch identifier on the main panel to help identify the current window.

- Fixed: the Multi-hit toggle not correctly enabling or disabling the feature.
- Removed: the non-working trap-spawn weapon mode on b42.22; food mode is retained.
- Fixed: ammo consumption not resuming after Unlimited Ammo was disabled.
- Improved: food search, ID and count inputs now share one row on the Traps page.
- Removed: Reset Loot and Timed Spawn.
- Removed: vehicle Direct Repair, Refuel, Send Other Player into Vehicle and Self Enter Nearby Vehicle.

- Added: a "worn spawn" mode on the Loot page - keep one wearable (its slot empty) and one food in your backpack, pick a target and click spawn; the target drops at your feet.

- Added: a multi-item spawn list on the Loot page - fishing-rod, corpse and timed spawn let you tick several items, add them to a list where you can change quantities, remove entries or stop, then run them in order (unbox spawn stays single-item).

- Changed: the animal species filter in ESP "Animal info" now supports multiple selection - pick any number of species (with select-all/clear), and the button shows the current state (all / selected count / none).

- Build: version bumped to 3.2.7.

## [3.2.6]

- Renamed: "Crit Max" is now "Increase Critical Chance" to clarify that it raises weapon critical chance rather than guaranteeing critical hits; behavior and saved settings are unchanged.

- Fixed: "Headshot only" no longer affects melee attacks or shoving, including while holding a firearm; it can be toggled independently of "Increase Critical Chance".

- Added: a new "Open-Box Spawn" mode for item spawning on the Loot page - pick the target items and quantity, then perform a single vanilla craft action on a carrier item from your bag to obtain them.
- Improved: installer size reduced from about 67MB to about 1.5MB.
- Improved: uninstalling now removes every leftover file in both the game folder and your user folder; your settings are kept encrypted on uninstall and restored automatically on the next install.
- Improved: smoother opening and typing across many panels - medical, mechanics, item search, item lists, the minimap and in-game overlays all do far less background work; typing in item search no longer stutters.
- Fixed: the exchange panel's failure message not showing in its warning color.
- Improved: the trap-spawn panel's status text now follows the interface language (EN/CN/RU).

- Fixed: an occasional background error when players joined or left a multiplayer server.
- Improved: vehicle instant-kill tuning - still one-hit kills, with a lower chance of tripping strict server checks.

- Added: a "Fishing" section on the Fun page - "Perfect Fight" toggle: while fighting a fish your line never snaps or slips off and reeling is much faster; once a fish is hooked, hold the reel button to bring it in quickly.
- Added: a "Fishing" section on the Fun page - "Auto Net Harvest" toggle: place a fishing net in water then enable it; while you stay nearby it keeps harvesting automatically (full bait, 15 hours' worth of catches per cycle, the net never breaks) and also grants fishing XP; turning it off stops it.
- Added: a "Fish Radar" toggle in the "Fishing" section on the Fun page - while on, it outlines underwater fish schools and chum spots within 60 tiles; cyan highlighted tiles = bite speed (brighter = faster); red circle = fish present (bigger circle, more fish); orange circle = depleted or spooked school; brown circle = your chum spot.
- Improved: the Loot page no longer stutters when opened or while typing in its search boxes (its item list sorting and filtering are much faster).
- Fixed: a continuous framerate drop while the Loot page (and other large list pages) stayed open.
- Added: a "Shoot through closed windows (in vehicle)" toggle on the Combat tab - with a firearm in hand, you can attack zombies outside while seated in a vehicle even with the window fully closed (firearms only; melee and shoving are unaffected).
- Added: an "Animal info" section on the ESP tab - "Show animal names" labels nearby animals with their name/species, "Animal radar" draws lines to animals within 150 tiles with the distance shown alongside, and a species dropdown filters which animals are shown.
- Added: a "Track livestock trailers" toggle in the "Animal info" section on the ESP tab - draws lines to livestock and horse trailers within 150 tiles with their names and distance labeled.
- Build: version bumped to 3.2.6.
## [3.2.5]

- Fixed: "No jamming" could, very rarely, make a single shot fail to fire in multiplayer.
- Changed: "Crit Max" now only forces critical hits with no separate knockdown toggle (vanilla crits always knock down, so knockdown comes free); "Increase Fire Rate" no longer stomps the knockdown flag either.
- Reworked: auto-drive cornering - much tighter corner radius, turns complete right at the bend, and the car arcs cleanly back onto the route afterwards (no more wide swings or drifting back at an angle); straight-line holding is also strengthened (no creeping drift, no unexplained mid-drive slowdowns); straight-road cruising speed is unchanged (sharp corners are taken at low speed).
- Added: a "Connect-time grant" toggle on the Survival tab - makes "God mode" and "Invisible" actually work in multiplayer (arm it before joining; changes need a reconnect; vanilla servers keep almost no log, anti-cheat servers record or kick - see the anti-cheat guide).
- Fixed: after turning "Connect-time grant" off and rejoining a server, the character could remain god-like on the server side (injuries healing instantly).
- Added: two troll features on the "Fun" tab - "Zombie Lure" (while on, continuously attracts zombies from a wide area toward you; toggle off to stop) and "Gather Zombies" (one click instantly pulls nearby available zombies into a ring around you). In multiplayer, Gather only affects zombies already targeting you - lure first, then gather.
- Fixed: "Unlimited carry" intermittently reverting on multiplayer servers (capacity flashing back, placement checks briefly failing) - it now takes effect at the read point and no longer races the server sync.
- Removed: the "Fast health regen" option - its server-side sync channel stopped working after the game update; retired for now (a replacement approach is archived for a future comeback).
- Fixed: "Attack range bonus" could not be reset once enabled, and the range adjustment had no effect (previously affected weapons are automatically restored to their vanilla range on adjust).
- Improved: autopilot cruise speed raised from 85% to 95% of the server speed limit, and the extra fixed 55 km/h cap is gone - the default cruise now follows min(server speed limit x 95%, vehicle top speed), a clear speed-up on open straights (automatic slowing for curves, obstacles and map edges is unchanged).
- Improved: autopilot detour speed raised from 20 to 25 (the low-speed squeeze/creep tiers are unchanged).
- Fixed: autopilot could misjudge "no detour needed" for obstacles sitting at a specific distance near the lane edge and ram them at full speed (such cases now fall back to the low-speed squeeze tiers or a proper detour).
- Fixed: build failure after the game update (internal adaptation).
- Added: a "Build" tab - place walls without spending materials (keep planks/nails out of your pack and the nearby ground, or they will be consumed normally; multiplayer only).
- Improved: the Build tab is now blueprint placement - aim the blueprint (auto-facing + R), press confirm (default `-`, rebindable) to build.
- Added: an "Unbox spawn" mode on the loot page - keep a carrier (jar box / log stack x2-x4 / firewood bundle) in your backpack, pick a target and count, then spawn; craft the matching unpack recipe once to get the items (multiplayer only; all carriers are prepared at once).
- Improved: the loot page mode switcher is now a dropdown (too many spawn modes for buttons).
- Fixed: "Unbox spawn" no longer eats the original ropes when unstacking log stacks (ropes are kept, targets are appended).

- Fixed: with "Unlimited endurance" on, the endurance icon flickered on and off (now it stays hidden and endurance is always treated as full).
- Improved: with "Unlimited carry" on, the heavy-load indicator and its side effects (slowdown, health drain) no longer appear.
- Added: a standalone `uninstall.bat` so the mod can be fully removed at any time without preparing the installer package.
- Fixed: "Autopilot" could get stuck crawling at very low speed (5 km/h) with repeated back-and-forth on some stretches and take a long time to break free (the avoidance tier could stay locked at the lowest setting and slow creeping was misread as being stuck, causing repeated reversing).
- Fixed: the "Unlimited endurance" toggle had no effect (it now works).
- Changed: "Unlimited carry" is back on the stable release's implementation (the health-drain report is still under investigation).
- Fixed: autopilot no longer wanders off when the route data is broken (it stops with a message and hands control back to you).
- Improved: when far from the route, the return leg is no longer repeatedly dragged down to low speed by obstacle avoidance.
- Added: the "Corpse spawn" mode now shows a red trace warning (same as "Fishing-rod spawn") - be aware it leaves a log entry on the server.
- Changed: the Loot page's "Fishing-rod spawn (any item)" section is now "Item Spawn (MP)".
- Changed: the "Timed spawn" description was trimmed to cover only the "Accelerate" toggle.
- Fixed: the "Multi-Hit Pro" description is updated (it no longer says damage is split among the targets).
- Fixed: "Timed spawn" now tells you it is multiplayer-only when used in single player (previously the button did nothing).
- Fixed: in the English/Russian UI the Loot page's "Count" label could overlap the mode buttons (space is now reserved per language).
- Fixed: in the Russian UI the Traps page's search label could overlap the search box when switching to weapon mode.
- Build: version bumped to 3.2.5.
- Added: a standalone car-kill tool - works without the main mod, toggle with the backslash key in game, zombies hit by your driven vehicle die on contact
- Fixed: autopilot stopping with a "no progress" error while following legitimate detours and long arcs on trips - it now tracks actual progress along the planned route; genuinely circling while stuck still stops and reports as before.
- Fixed: the manual cruise speed setting being wrongly capped by the vehicle's nominal top speed - the setting is now honored as-is, actual speed still depends on the vehicle, and automatic slowing for curves/obstacles/map edges is unchanged; note: settings above the server speed limit count as speeding on strict servers.
- Fixed: autopilot being stopped with a "no progress" error while cruising very long straight segments (such as highways) - a follow-up to the route-progress fix above: the portion of the current segment already driven is now subtracted correctly, so straight segments of any length no longer trigger a false stop.
- Fixed: autopilot endlessly circling in an ellipse on "turnaround" routes (destination behind the car, requiring driving ahead to a U-turn point first) - it now follows the return direction normally after the U-turn; genuinely circling while stuck still stops and reports as before.
- Changed: "Prohibit the execution of files with the mention of a cheat" on the Exploits page now defaults to unchecked - enable it manually if needed.
- Added: the main panel and the mini-map remember their last screen position - after moving them, the next open or game session restores the spot (factory reset returns them to the default positions).
## [3.2.4]

- Fixed: "Vehicle teleport" could get you kicked on some servers (the pace now adapts to the server's settings and it waits for the vehicle to stop before starting; long trips take slightly longer but are stable).
- Improved: long-distance "Vehicle teleport" is faster and steadier - each step now covers much more ground (far fewer steps) and landings are watched frame by frame, so only a genuine fall aborts and rolls back (normal terrain height changes are no longer treated as failures).
- Improved: repair and similar actions now read the game's own completion receipts - if the server rejects a step it stops immediately with a message instead of waiting on a fixed timer.
- Fixed: "Repair vehicle" could not be cancelled once started (clicking the button again during the repair now stops it immediately, giving you back control at any time).
- Changed: "Repair vehicle" now takes about 2 seconds per part (vanilla takes about 4-5) and walks to each part's position before working on it, the same way the vanilla game does.
- Added: while sitting in a vehicle the map right-click menu gains a "Vehicle teleport" entry - one click moves **you and the vehicle together** to the target in short automatic steps (it waits or stops safely when the destination is not ready instead of dropping the car into unloaded terrain; only the driver can move the vehicle, passengers get a message explaining why).
- Fixed: the "Vehicle teleport" entry could be missing from some map right-click menus (the big map now behaves the same as the map panel).
- Added: a one-line feature self-check is printed to the console on entering the game (OK-FEAT / FAIL-FEAT) so you can see at a glance whether the install is complete.
- Fixed: "Repair vehicle" did not actually work before (it now repairs part by part the same way the vanilla game does, after getting out of the car, and the result is synced to the server and other players).
- Changed: "Repair vehicle" now takes its item only from **this vehicle** (trunk first, then glovebox and seats) and consumes nothing; each repaired part shows a message above your head saying what was used and that it was not consumed; if the vehicle holds no usable item it stops with a message (your inventory is never touched).
- Fixed: an invisible player's map marker now disappears 5 seconds after their coordinates stop updating instead of being pinned on the map.
- Improved: per-frame cost of the online player list and the map markers (the player list and vehicle list are no longer rebuilt every frame), so the map holds a steadier frame rate.
- Fixed: the installer could report success while some features were silently left out (it now reports the failure clearly and keeps the installer package instead of claiming success).
- Fixed: a meaningless message in the install log used to hide the real reason a patch failed (the log now names the patch that did not apply).
- Fixed: one kick-interception patch that had silently stopped working after a game update (its target was renamed; now corrected).
- Fixed: autodrive no longer gets wrongly boxed in by a wreck that sits off to the **side** of the road (it used to keep braking even after steering past it).
- Fixed: junctions that were wrongly treated as unreachable (neighbourhoods reached via Patton St etc.) - destinations inside road-connected neighbourhoods now get a proper all-on-road route instead of a bogus detour across open country.
- Fixed: navigation still dropped to 10 km/h for no apparent reason while passing obstacles (it now holds a steady 20 km/h throughout the pass and only brakes when right behind an obstacle).
- Fixed: routes to a few destinations still had a stretch running across open country (the line now stays on roads; when no road reaches the destination the car stops at the nearest road and tells you to drive the rest).
- Changed: navigation no longer cuts across open country to reach a destination - if no road reaches it, the car stops at the nearest road and tells you to drive the rest yourself.
- Improved: road network connectivity for navigation - stretches of road split into separate pieces by the map data are now joined correctly, reducing pointless detours.
- Fixed: navigation drew detours that swung out and doubled back at some junctions, or cut diagonally across grass (it now goes through the junction along actual roads).
- Fixed: navigation could stay frozen for a long time after getting wedged among parked cars (it now backs up a short distance and finds a way through).
- Improved: the "crush by creeping" wiggle and the navigation blocked-creep now share the same motion (same rhythm, range and speed cap).
- Fixed: navigation to destinations inside compounds / custom maps drew a route straight across open country (it now detours along actual roads - a longer road route is preferred over cutting across terrain).
- Fixed: navigation came to a complete standstill at rows of parked cars (it now squeezes slowly through passable gaps; when truly boxed in it keeps manoeuvring instead of stopping dead).
- Fixed: obstacle pass-through speed differed by travel direction on the same road (normal one way, only 10 km/h the other way).
- Improved: route planning overhaul - routes used to take huge detours or cut across open country (side roads and estate driveways were missed); they now follow actual roads closely.
- Fixed: left-right weaving while driving straight along the navigation line (now tracks the line smoothly).
- Fixed: creeping in place and never getting past staggered parked cars (now slaloms through the gaps; stops and waits only when truly boxed in).
- Fixed: gear hunting 1↔N and a flashing cruise-control light during auto-drive (now drives on the game's vanilla cruise control at a steady speed).
- Fixed: cruise speed on the vehicle dashboard showing decimals (now integer, same as vanilla).
- Changed: obstacle pass-through speed raised from 10 km/h to 20 km/h.
- Fixed: auto-drive could freeze in place after reversing out of the way at a blocked intersection (it now continues the detour).
- Improved: cornering cruise speed raised from 10 km/h to 30 km/h (sharper corners still slow down further automatically).
- Fixed: the menu could not be opened after joining a multiplayer server (the loader cache now reloads automatically when the game resets its environment).
- Improved: navigation now uses the fuller map road data - in areas without named streets (tracks, rural roads, custom maps) it follows visible roads instead of cutting straight across.
- Fixed: navigation braked too late for corners and overshot (it now slows down ahead of the bend).
- Fixed: navigation could not get through intersections / staggered parked cars, or scraped other vehicles (it now picks a passable gap; when fully blocked it holds in place to stay mobile instead of stopping dead).
- Added: "Diagnostics log" toggle in the "Navigation Mode" module (troubleshooting: record a drive and share the log to help pinpoint issues).
- Added: keybind panel - customize menu hotkeys; settings survive reinstalls.
- Changed: loot page UI simplified, count input removed (fishing-rod spawn creates one item at a time).
- Fixed: with "Super Multi-Hit" enabled, only the closest few zombies took meaningful damage per swing (all targets in range now take full damage; combined with attack range bonus, a single swing clears a whole horde).
- Fixed: repeated braking and re-accelerating when auto-driving through turns on the navigation line (corners are now passed at a steady low speed).
- Fixed: being pushed back or stopped dead by roadside objects (signs, mailboxes, fences) while no-clipping.
- Fixed: still slowing down when driving through trees, lamp posts, trash cans (now all static obstacles at full speed).
- Fixed: overly sharp steering when merging back onto the road after detouring (now merges smoothly).
- Improved: detours now maintain a steady crawl like the game cruise control, no more surging and braking.
- Improved: detours now pass obstacles at a steady crawl (10 km/h) instead of surging and braking.
- Fixed: detour geometry is now aligned with the road direction, fixing erratic back-and-forth weaving after passing.
- Fixed: vehicle circling endlessly around an obstacle after detouring instead of merging back onto the route.
- Fixed: swinging back and forth when merging back onto the road after detouring (now merges smoothly).
- Fixed: circling in place behind an obstacle after detouring; stuttering during detours (now smooth).
- Fixed: stuttering brake-accelerate cycles while detouring around obstacles (now a smooth low-speed detour).
- Fixed: vehicles feeling sticky and extremely slow when no-clipping through trees/bushes/shrubs (now same speed as buildings).
- Improved: auto-drive now brakes smoothly by distance to a blocking vehicle ahead (no more crashing into blocking vehicles under any circumstance).
- Fixed: detour passing too close to the obstacle; overshooting the destination after a detour; blocked-wiggle rushing toward the obstacle from far away.
- Fixed: auto-drive avoidance crashing head-on into blocking vehicles on straight roads (detour side flip-flopping, plus detour line grazing the obstacle).
- Improved: "Wiggle kill" now includes instant kill on contact, and wiggle stays locked in a small back-and-forth range instead of drifting backwards.
- Changed: removed the hint text from the "Utility" module.
- Fixed: temp weapon jamming with no way to clear it (temp weapons no longer jam).
- Changed: new Vehicle page module renamed to "Utility".
- Added: "Combat" module on the Vehicle page (wiggle kill / vehicle instakill / vehicle no-clip). All three are always ON during navigation; the toggles only apply to manual driving. Settings are saved automatically.
- Added: route display on the map — after right-click anchoring, the navigation route is drawn as a solid blue line on both the world map and minimap (along street centerlines; orange straight line when no road network), destination marker kept.
- Improved: navigation now follows main roads strictly — route planning uses the exact same street data as the map itself, so the route sticks to street centerlines and never cuts through blocks; one right-click anchor plans the whole trip, cross-map trips complete in one go, with a straight-line fallback when no road network is available.
- Fixed: navigation not following streets and beelining straight on certain map mod combinations.
- Improved: long cross-town route planning — gaps not covered by street data are bridged with short straight segments, cross-map routes plan in one go.
- Improved: route display — after manually taking over or reaching the destination, the navigation line and destination marker stay on the map until a new destination is anchored.
- Fixed: occasional black screen and vehicle sinking into the ground when taking back manual control while driving through walls.
- Fixed: navigation repeatedly rocking back and forth at corners and U-turns; also repeatedly reversing again just as it was about to rejoin the route.
- Improved: navigation steering rewritten — steadier on straights, tighter corner tracking, oscillation and wobble issues resolved at the root.
- Improved: navigation speed control rewritten — smooth deceleration before corners, steady stopping behind obstacles, no more sudden braking or crawling on straights, and stable gears.
- Changed: navigation is now pure line-following — it drives straight along the route to the destination, plowing straight through/pushing past everything on the way (zombies die on contact), no longer slowing, stopping or reversing around obstacles; only unloaded map areas still make it stop and wait. U-turns are now done as a single forward arc.
- Fixed: navigation mistaking roadside parked cars and street lamps for obstacles dead ahead, causing stop-go driving and even repeated reversing on straights.
- Fixed: cruise speed setting being capped by the default speed limit — the set cruise speed now applies directly (still capped by the vehicle's physical top speed).
- Fixed: navigation taking a detour when anchoring straight ahead on the same road — the route now extends directly forward from the road under the vehicle.
- Added: "Clear navigation line" — a map right-click menu option to manually remove the navigation line and destination marker (for when you take over and head elsewhere).
- Added: "Resume navigation" — after taking over manually, one click in the map right-click menu resumes auto-drive along the original route to the original destination.
- Added: "Autopilot" (Vehicle tab) — sit in the driver seat, press M and right-click "Auto-drive here" on the map: speed, corners, obstacle avoidance, waiting for unloaded map areas and arrival braking are all automatic; re-anchor at any time to reroute, any driving key takes over instantly; the Vehicle tab offers cruise speed (0 = auto) and obstacle policy (slow detour / stop and wait / low-speed push).
- Added: "Super multi-hit" (Combat tab) — one swing hits up to 10-20 targets (adjustable) in all directions (behind you too); "Apply" = active, "Reset" = back to vanilla.
- Added: "Temp weapon" (Combat tab) — temporarily swap your held weapon for any firearm from the list: full ammo and condition, ready to fire; "Swap back" instantly restores the original item; zero server traces (gunshots are audible server-wide).
- Changed: new "Combat" tab — combat boost, super multi-hit and temp weapon live here; the former "Character" tab is renamed to "Survival".
- Fixed: temp weapon list appearing empty; its search bar now matches the Exchange page design (Name/ID fields with clear buttons).
- Changed: temp weapon no longer shows the red warning note (visible only on screen, not verifiable in server logs).
- Changed: the VHS teaching search (Player tab) now matches the Exchange page design (Name/ID fields with clear buttons).
- Fixed: the Player tab erroring and failing to open.
- Changed: the Combat tab icon has been redrawn to match the other tab icons.
- Fixed: autopilot — the full map (M) right-click now offers "Auto-drive here" too; fixed the error when starting after anchoring a target; fixed the error when switching the obstacle policy.
- Fixed: the "Temp weapon — swap" button erroring out on click (generating and swapping the held weapon now works).
- Fixed: the temp weapon search bar layout where labels and input boxes overlapped into a jumble.
- Improved: autopilot obstacle handling — static obstacles (fences, lampposts, guardrails, walls) now trigger early slowdown and detours instead of head-on collisions; rerouting after getting stuck is more responsive.
- Improved: autopilot keeps a steady gear at low speed and while waiting (no more N/1 flip-flopping).
- Fixed: errors on every gunshot and on "Swap back" in temp weapon (shooting itself worked).
- Fixed: autopilot not moving after anchoring a target (steering worked, car stayed put).
- Changed: the multi-hit family is renamed for consistency — "Group-Hit on zombies" is now "Multi-Hit", and the advanced version is "Multi-Hit Pro" (Russian: "Групповой удар" / "Групповой удар Pro").
- Changed: the Multi-Hit Pro note has been reworded and now sits right below the feature (all languages).
- Fixed: autopilot grinding through zombie crowds at low speed — it now stops in front and detours through visible gaps, prioritizing the destination.
- Improved: autopilot cornering and edge tracking are much steadier, greatly reducing scrapes with lampposts and fences.
- Changed: the obstacle policy no longer includes "Stop and wait" — only "Slow detour / Low-speed push" remain.
- Fixed: the autopilot destination marker staying on the map after arrival (or after leaving the driver seat).
- Fixed: autopilot getting stuck dead against bushes, lampposts or fences — it now reverses out, re-plans the route, and gives up with a clear notice only when a passage truly is impossible, instead of grinding in place forever.
- Improved: autopilot now also senses bushes and hedges it previously could not "see", slowing down and detouring early.
- Changed: "Autopilot" is renamed to "Pseudo-Autopilot" (all languages) — it was never a real autopilot anyway.
- Added: while "Pseudo-Autopilot" is driving, the vehicle can pass through small obstacles such as fences, lampposts and bushes (no more slowing to a grind, no more getting stuck — it just slips through; zombies and other vehicles are still avoided); normal collisions are restored on arrival or exit.
- Changed: the obstacle policy option is gone — zombies are now always pushed through at low speed (no more stopping to detour; routes stay smooth and steady), while other vehicles and unloaded map areas are still avoided as before.
- Changed: "Pseudo-Autopilot" simplified — after anchoring, it follows the road network straight to the destination (grass and fields don't count as roads) with no frequent re-planning; zombies along the way die on contact while the car takes zero damage and is never stalled by crowds; narrow alleys no longer fail with "no route found".
- Changed: "Pseudo-Autopilot" is renamed to "Navigation Mode" (all languages) — the map context menu now reads "Navigate here".
- Fixed: occasional spinning in place before departing; cornering no longer overshoots off the road into woods as easily; the pass-through obstacle speed limit is raised from 12 to 30 km/h.
- Changed: the Navigation Mode panel is streamlined — the stop button is removed (any driving key takes over instantly, which stops it) along with the duplicated status text while driving; also fixes vanilla error spam when browsing seat containers of a vehicle you have driven far away from.
- Removed: the "Online players" list on the info page (no longer needed; map player markers are unaffected).
- Fixed: navigation occasionally looping back and forth on the same stretch of road forever (routes no longer fold back on themselves; if it ever circles again, it stops automatically after about 20 seconds with a message).
- Fixed: the vehicle driving erratically while the big map (M) is open (navigation keeps driving properly while you read the map; the map's "toggle symbols" hotkey no longer triggers a false takeover stop).
- Improved: the fallback speed limit when navigation drifts off its route line is raised from 10 to 20 km/h.
- Improved: after finishing an avoidance detour, navigation resumes its normal speed as soon as it nears the route line, instead of crawling at 20 km/h all the way back onto it.
- Fixed: navigation could creep in place forever when roadside parked cars/wrecks left no comfortable gap (it now backs up briefly to re-scan; if still unsolvable it keeps manoeuvring in place instead of deadlocking).
- Improved: navigation gained a "slow thread" tier - extremely narrow gaps (cars parked on both sides) are now threaded through at a crawl instead of being declared blocked.
- Fixed: navigation drove straight past turns it should take when threading past roadside cars (the avoidance path now follows the route around corners; previously it could be dragged tens of cells past the junction and have to come back).
- Improved: after avoiding an obstacle, speed now ramps back up progressively as the car rejoins the route, instead of staying at 20 km/h for the whole merge.
- Changed: obstacle squeeze-through speed raised from 8 to 10 km/h.
- Fixed: opening the vehicle mechanics window and similar screens could cause cheat flags to be recorded by the server (the reported data no longer includes this software's feature flags).
- Improved: the "Unlimited carry weight" implementation (dragging items is no longer weight-limited, with far less network traffic; behaviour unchanged).
- Fixed: "Zombies don't attack" could be reported under some anti-cheat frameworks.
- Fixed: "No muscle strain" and "Full limb recovery" occasionally rolling back in multiplayer.
- Fixed: navigation reversing repeatedly in front of extremely narrow gaps without getting through (it now retries with a tighter line).
- Improved: navigation recovery speed when rejoining the route from a large deviation (no longer capped at 20 km/h the whole way).
- Fixed: "Unlimited carry weight" slowly draining health in multiplayer (carrying heavy loads no longer triggers health loss).
- Fixed: "Unlimited endurance" could be reported under some anti-cheat frameworks.
- Build: version bumped to 3.2.4.


## [3.2.3]

- Added: "Guns always hit (ignores environment)" (Character tab - Combat) — firearms no longer miss due to rain, fog, darkness, panic, movement or other conditions; stacks freely with "Headshot only" and "Crit Max".
- Changed: "Instant kill" no longer extends weapon range; engagement range is back to the weapon's original values. One-hit-kill capability unchanged.
- Reworked: the "Players" tab — player info and recipes merged into one module, a new "VHS lessons" module added, traits and skills shown as separate sections.
- Added: "VHS lessons" (Players tab) — search and boost any skill in one click; requires a playing radio/TV nearby (vehicle radios work), and an inventory radio is placed out automatically when none is around; the server's media XP cap setting may limit the effect.
- Added: "Corpse spawn" (Loot tab, multiplayer only) — a corpse carrying the chosen items instantly appears at your feet; loot it after the kill.
- Added: "Timed spawn" (Loot tab, multiplayer only) — uses the game's own take-bricks action so the item is real and persistent (and visible to others), with an "Accelerate" toggle.
- Fixed: hint text overlap on the "Loot" tab.
- Build: version bumped to 3.2.3.

## [3.2.2]

- Added: "Fun" tab — ① "Send as another player": post chat messages under any online player's name (server-wide or say/30-tile channel; the target player can't see the message themselves, multiplayer only); ② "Zombie skin": wear a rotting zombie skin in one click (light/heavy rot plus a rotten-face option, a new look each click, skin and face combine freely).
- Added: "Swap" tab — consume clothing from your inventory to obtain any clothing/bags/armor in the list (mod items included).
- Added: "Attack range bonus" (Character tab - Combat, adjustable 0-4 tiles).
- Changed: "Attack speed" cap tightened from 3.0 to 2.5.
- Improved: "Item Radar" searches now run in small background steps — no more periodic stutters while moving or picking up items; the frame stays smooth, and old markers keep showing until the refresh completes.
- Improved: minimap overall cost — the game runs smoother with the minimap always open, and pre-existing occasional hitches no longer get stretched out.
- Fixed: "Learn all available crafting recipes" not working in multiplayer — recipes now sync to the server, pass crafting validation, and persist through relogging.
- Changed: "Learn all available crafting recipes" moved to the Character tab.
- Fixed: buttons on the "Other" tab were clickable while unavailable — unavailable buttons are now greyed out and unclickable (e.g. vehicle mechanics when no vehicle nearby).
- Build: version bumped to 3.2.2.

## [3.2.1]

- Feature: "Unlimited condition (held item)" and "Auto-repair items" now also restore a weapon's "Head condition" — the second durability bar of axe/hammer-type weapons.
- Added: an "Item Radar" tab — search the whole item database, with freely combinable minimap-marker and tracking-line switches; the "Items" page list reworked, lighter and faster.
- Added: tracking lines are drawn even off-screen, labeled with name/count/floor/distance; tracking range extended to 56 tiles.
- Fixed: exact full-name item search and tracking-target selection; tracking lines pointing too high; tracking lost after toggling the minimap Item button; language switching not applying; Trap tab hint position and special-character name search.
- UI: tab switching keeps inputs and checkboxes; "Reset to defaults" button in Settings; tighter "Attack speed" row; nav "Items" labeled "Items(SP)"; shorter Russian nav labels; overall performance improved.
- Build: version bumped to 3.2.1.

## [3.2.0]

- Added: "Farming" tab — crop management (grow / ripen / water / cure / harvest / remove, adjustable range) + tool-free digging, seed-free sowing with auto-watering (supersedes the "Cheat farming mode" toggle).
- Added: "Create Char" tab — add/remove traits freely, set skill levels, unlock all clothing at creation.
- Added: "True Night Vision" (render-level full brightness); "Reveal Map" button on the Map tab; "Repair worn clothing" and "Pad worn clothing with leather strips" toggles.
- Features: map teleport reworked into "Pathfind & fast-move"; "Unlimited ammo" covers all backpack magazines; "Auto-repair items" works in multiplayer and maxes sharpness; "Zombies do not attack the player" works in multiplayer (no chasing, no biting).
- Features: "Trap" tab weapon mode — spawn any melee weapon or firearm (multiplayer), with batch count.
- Removed: "No corpse sickness" — testing showed it only hides the indicator.
- Renamed: "Marksman Mode" → "Increase Fire Rate"; "Full limb restore" → "Fast health regen (not godmode)"; "No muscle strain" → "Disable muscle strain".
- Fixed: night vision indoors; farming page blank and button errors; context-menu crash in some mods; "Repair worn clothing" not cleaning blood and invisible to others; vehicle hotwire now auto-disables; debug-mode toggle no longer restarts the game.
- UI: nav "Exploit" renamed "Other"; multiplayer sync-protection hint on the Players page; execution-block toggles remember settings.
- Build: version bumped to 3.2.0.


## [3.1.9]

- Features: 9 items from the 2026-08-19 plan — new Vehicles tab (unconditional engine start / repair / refuel; the engine still needs fuel and battery), "No jamming" and "Creation Boost" (all traits / max skills / starting outfit); Unlimited carry and "Zombies do not attack the player" now work in multiplayer (no chasing, no biting).
- UI: **full cyberpunk-style redesign** — icon+label nav tiles, adaptive multi-column layout, unified chamfered neon skin, aligned CN/EN/RU texts.
- UI: the "Visuals" tab is now "ESP", reorganized into four flat modules; the Character tab reorganized into five modules.
- Feature: zombie info is now an overhead health bar; new zombie radar; vehicles show name + power/top speed.
- Feature: Reset Loot (F9) refreshes instantly — no manual container reopening.
- Fixed: several rounds of ESP feedback — zoom misalignment, HP bar style, text sizes, vehicle power units.
- Fixed: playtest issues — Character tab failing to open, Marksman Mode model distortion, "Repair vehicle" error; Vehicles nav icon redrawn as neon line-art.
- UI: "Vehicle unconditional hotwire" moved into Vehicles, split into "Start engine unconditionally (once / auto-retry)", auto-unchecks on success.
- Renamed: "Bypass debug mode prohibition (type 12)" → "Unlock debug privileges (SP)", five affected toggles gain a "(SP)" suffix.
- Renamed: "Disable recoil" → "Marksman Mode" (multiplayer fire-rate safety bound); "Timed Action Instant Cheat" → "Instant progress bars"; "Multi-Hit on zombies" → "Group-Hit on zombies" (CN/EN/RU).
- Fixed: debug-privilege unlock aligned with B42 (multiplayer never touches Core.debug); Info tab anti-cheat status now reports Permission/Movement separately.
- Fixed: the Players tab info text leaking outside the panel while scrolling.
- Docs: Farming tab plan finalized, not yet implemented.
- Build: version bumped to 3.1.9.

## [3.1.8]

- Feature: Headshot only for firearms — every hit is a headshot (3x damage).
- UI: closing the menu now hides it — reopening restores the previous tab and scroll position.
- Fixed: language switch takes effect immediately (texts no longer require a page switch to refresh).
- UI: "Headshot only" and "Auto-repair inventory items" checkboxes swapped positions.
- Fixed: NoClip / Invisible / God mode / Zombies don't attack now work in single-player again (requires enabling "Bypass debug mode ban (type 12)"). Note: ineffective in multiplayer.
- Feature: Vehicle unconditional hotwire — instantly hotwires and starts the vehicle locally; auto-disables after 30s. Toggle moved to the Character tab, above "Auto-repair inventory items".
- Fixed: fishing-rod item spawn — restored the Loot page spawn UI (previously overwritten during a sync).
- Build: version bumped to 3.1.8.

## [3.1.7]

- Feature: Infinite ammo + ammo spawning — ammo refills automatically when empty (magazine weapons generate per magazine).
- Feature: CritMax — main-hand weapons always crit and always knock down.
- Feature: Custom attack speed multiplier (1.0-3.0) with input box and Apply/Reset buttons.
- Removed: crit damage multiplier — ineffective in multiplayer (server-authoritative damage).
- UI: button text vertically centered and auto-width (no overflow after language switch); loot page spacing increased.
- Fixed: installer now cleans leftover game files before installing (install no longer rejected by stale leftovers).
- Fixed: infinite durability for held items in multiplayer.
- Build: slimmer dependencies (3 small jars); JDK25 and Gradle 9.1.0 required.
- Fixed: server sync protection — because the server force-rolls back skills/stats, level-ups only take effect locally while the feature is enabled and are lost after a reconnect.

## [3.1.6]

- Feature: "Loot reroll" tab — resets loot records for all containers in a radius (default 10), reopened containers get re-rolled by the server, gun cabinets/ammo boxes can yield weapons and ammo; F9 hotkey; multiplayer only.
- Feature: "Fishing rod spawn" section (self-hosted servers only) — inject any item via fishing rod, ~5-8 s per item.
- Fixed: "server sync protection" toggle not working.
- UI: full panel restyle — RE2 remake style + frosted glass (main window, sidebar, buttons, tables, floating windows, popups); fixed glass dimming and text overlap.

## [3.1.5]

- Feature: "Trap" tab — search and spawn food (must stand next to a placed trap).
- Feature: F10 hotkey for container loot reset.
- Changed: multi-hit, 360° vision and three anti-detection toggles now enabled by default.
- Removed: item swapping — no viable server-side channel.

## [3.1.4]

- Fixed: 3D avatar in the player editor.
- Changed: minimap "items" layer now off by default.

## [3.1.3]

- Fixed: item radar missing items on corpses.
- Fixed: minimap quick-toggle bar and main panel checkbox now two-way synced.
- Fixed: minimap could not open.

## [3.1.2]

- Feature: item search + minimap markers — scans a 48-tile radius (floor ±1) across furniture/containers, ground items, bags and vehicle containers.
- Feature: minimap quick-toggle bar (me / players / vehicles / zombies / items).
- Feature: markers refresh automatically as the character moves.
- Fixed: replaced APIs unavailable in the B42 Lua VM; added a static check that blocks disallowed syntax before builds.
- Changed: minimap default size 256→300.
- Docs: README added; install flow unified to build.bat → install.bat.

## [3.1.0]

- Initial release: Project Zomboid B42 community port based on dei0/EtherHack.
