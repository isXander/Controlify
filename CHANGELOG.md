# Controlify {version}

This version has the following targets:
{targets}

**By donating on my [Patreon](https://patreon.com/isxander), you will gain access to builds of Controlify for splitscreen support and snapshot versions**

## Changes

- Added support for Minecraft 26.4, on Fabric and NeoForge
- Added a GUI Done action, bound to Start by default. It resumes the game from the pause menu.
- The on-screen keyboard's Enter key is now a Done key. Chat sends the message, a sign saves and closes, and other text boxes close the keyboard.

## Bug fixes

- Fixed the on-screen keyboard's Enter shortcut doing nothing, because it was bound to the pause action, which can't fire while a screen is open
- Fixed Controlify blocking mouse, keyboard and touch input on Android launchers that share SDL's event queue with the game, such as ZalithLauncher2 (#1028)
- Fixed an invalid identifier in the FancyMenu compatibility action (#1026)
