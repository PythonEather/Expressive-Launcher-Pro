# Changelog

## 1.0beta4

- Fewer frame drops when flinging the app drawer: less work per tile, and the letter strip no longer redraws the whole list.
- Added a speed profile, so Android can compile the launcher ahead of time.
- The icon cache is smaller (32 MB) and is freed when the phone runs low on memory.
- Icons for up to 400 apps are drawn ahead of time.

## 1.0beta3

- Liquid Glass stays, without the iOS look: Android drawer, switches, sliders, settings cards, menus, edit mode and widget picker.
- Desktop plugins run on QuickJS and are drawn natively. WebView is no longer used.
- Plugins that need HTML or the DOM stop working. Canvas plugins use a smaller set of drawing calls.
- Theme switching no longer animates colours underneath the fade.
- App drawer: icons are drawn ahead of time and tiles no longer play a move animation.
