# Local Compile Dependencies (`local-deps/`)

To build a specific target from source, place the corresponding Sodium / Sodium Extra (or Embeddium / Rubidium Extra) client mod JARs from Modrinth or CurseForge into this directory with the filenames expected by each subproject's `build.gradle`:

| Target | Required files in `local-deps/` |
|---|---|
| `fabric-1.20.1` | `sodium-fabric-1.20.1.jar`, `sodium-extra-fabric-1.20.1.jar` |
| `forge-1.20.1` | `embeddium-forge-1.20.1.jar`, `rubidium-extra-forge-1.20.1.jar` |
| `fabric-1.21.1` | `sodium-fabric-1.21.1.jar`, `sodium-extra-fabric-1.21.1.jar` |
| `neoforge-1.21.1` | `sodium-neoforge-1.21.1-inner.jar` (extracted from `META-INF/jarjar/net.caffeinemc.sodium-neoforge-*-mod.jar`), `sodium-extra-neoforge-1.21.1.jar` |
| `fabric-1.21.8` | `sodium-fabric-1.21.8.jar`, `sodium-extra-fabric-1.21.8.jar` |
| `fabric-1.21.10` | `sodium-fabric-1.21.10.jar`, `sodium-extra-fabric-1.21.10.jar` |
| `fabric-1.21.11` | `sodium-fabric-1.21.11.jar`, `sodium-extra-fabric-1.21.11.jar` |
| `fabric-26.1.2` | `sodium-fabric-26.1.2.jar`, `sodium-extra-fabric-26.1.2.jar` |
| `fabric-26.2` | `sodium-fabric-26.2.jar`, `sodium-extra-fabric-26.2.jar` |
| `fabric-26.3` | `sodium-fabric-26.3.jar`, `sodium-extra-fabric-26.3.jar` |

Third-party mod binaries are intentionally excluded from this repository to respect their respective licenses (LGPLv3 / Polyform Shield).
