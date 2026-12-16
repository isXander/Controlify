# Controlify {version}

This version has the following targets:
{targets}

[![](https://short.isxander.dev/bisect-img)](https://short.isxander.dev/bisect)

**By donating on my [Patreon](https://patreon.com/isxander), you will gain access to builds of Controlify for splitscreen support and snapshot versions**

## Changes

- Renamed the FancyMenu action to `controlify-open-settings`; older FancyMenu versions still resolve `controlify:open-settings`
- On FancyMenu 3.7+, layouts that used the old action ID need it re-added once; FancyMenu also logs an expected error line about the rejected identifier
- Make mixin more compatible with other mods
