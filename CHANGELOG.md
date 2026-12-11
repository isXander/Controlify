# Controlify {version}

This version has the following targets:
{targets}

**By donating on my [Patreon](https://patreon.com/isxander), you will gain access to builds of Controlify for splitscreen support and snapshot versions**

## Changes

- Sneak and sprint are now each split into a hold action and a toggle action, replacing the Toggle Sneak and Toggle Sprint settings. Bind either one, or both, even to the same button (for example, tap to toggle and long-hold to hold). Your existing setting and binding are carried over.
  - Sneak (Toggle) works like Bedrock: while flying or swimming, it toggles descending.
  - The toggle actions use a tap by default, so a long press on the same button can do something else.
  - Their bindings are also in the Gameplay group of the general settings, and the Gyro Button binding is in the gyro settings.
- Sprint no longer drives Minecraft's sprint key mapping.
- Every action's gesture can now be changed per binding (for example, jump on a long press), not only a chosen few. For resource packs and mods, activator leaves are now editable unless they set `"editable": false`, and an activator with several `pulse` or `span` leaves must mark all but one as not editable.
- The in-game button guide no longer shows Use when looking at a block that does nothing when used, like stone. For resource packs and mods, this is the new `controlify:looking_at_interactable_block` fact.
- For resource packs and mods, a contextual fact can now build on its definition in a lower priority pack by referencing its own ID, instead of only replacing it. A fact referencing itself used to fail the whole fact reload.
- Button glyphs now only show a gesture badge for a long press or long hold, using one badge for both. Tap and release no longer have a badge, and the binding tooltip names the gesture of every binding. Resource packs can still map a badge for any gesture.
- Secondary navigation up and down in chat now steps through your message history when no command suggestions are open, like the arrow keys on a keyboard.
- Add new `controlify:inv_swap_offhand` action (thanks Wyvest).
- Fix crash in NeoForge 26.4 since a new beta build broke it.
- Forward Tab and Up/Down to ChatScreen from on-screen keyboard (thank you Joshua).
- Re-add Sodium and Iris compatibility in 26.4
