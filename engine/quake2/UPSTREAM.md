# Engine source provenance

`Quake-2/` is based on the SDL2 Linux/macOS port by Niclas Lindstedt:

- Repository: https://github.com/niclaslindstedt/quake2
- Pinned source revision: `dc6b249bb8b46daf69b64e574466688bf3e7e4b6`
- Upstream engine source: id Software Quake II 3.21 GPL release, with a modern SDL2 platform layer.
- License: GNU GPL version 2; see [`LICENSE`](LICENSE).

The imported source is vendored (not a submodule) so Trinity-specific engine and gameplay changes can be tracked in this repository. Trinity currently changes the SDL window caption to **TRINITY 3030**. Keep upstream attribution and GPL notices intact when modifying or redistributing this engine.

The original Quake II PAK files, maps, textures, models, sounds and videos are not included. They remain copyrighted game data and must not be committed here. The CI workflow builds the engine binaries and modules only; it does not package proprietary game data.
