# Changelog

All notable changes to SmoothThai are recorded here.

## 0.1.5

- Before the game starts, download Caxton in a small Minecraft-styled window if it is missing, then ask for a restart so it loads (Fabric, Forge and NeoForge; skipped on macOS and headless). The in-game installer remains as a fallback.

## 0.1.4

- Add your own fonts: drop `.ttf` files into `config/smooththai/fonts/user/`, press Refresh in the SmoothThai settings, and pick them from the list (1.20.1 and 1.21.1).
- Settings screen: open-fonts-folder and refresh buttons, and fix a double resource reload when closing the screen after changing the font or size.

## 0.1.3

- Bundle nine selectable Thai fonts — Noto Sans Thai, Sarabun, Prompt, Kanit, IBM Plex Sans Thai, Mitr, Mali, K2D, and Niramit — each subset to the glyphs the game uses.
- Add a Thai Font picker and a Thai Font Size slider to the Video Settings screen (1.21.1).
- Expose the font and size options in the Sodium / Reese's Sodium Options config page and the ModMenu config screen.
- Fix Thai vowels and tone marks rendering in the wrong position or disappearing with Noto Sans Thai.

## 0.1.2

- Add Minecraft 26.3 support for Fabric and NeoForge.
- Bundle Caxton 1.2.0-alpha.3 for Minecraft 26.3.
- Restructure the repository into one self-contained build per Minecraft version.
- Move shared Java sources and resources to `shared/`.
- Resolve Caxton from Modrinth Maven instead of committing jars.
- Add build, verification, documentation, and CI tooling.

## 0.1.1

- Document the Iris/shader font-rendering known issue.
- Bump the release version.

## 0.1.0

- Initial release for Minecraft 1.20.1 (Fabric, Forge) and 1.21.1 (Fabric, NeoForge).
- Bundle Noto Sans Thai and Caxton.
