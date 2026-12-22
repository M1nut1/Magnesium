# Magnesium

An all-in-one performance mod for Minecraft 1.20.1 (Forge), with parts written in Rust: faster rendering and loading, distant terrain and built-in shaders, with the same gameplay.

**Download:** [Modrinth](https://modrinth.com/mod/magnesium-optimization)

## Where things are

| Folder | What it contains |
|---|---|
| `src/main/java` | The mod |
| `src/main/resources` | Mixin lists, translations, licenses and the prebuilt libraries |
| `rust` | Source of the native libraries in `src/main/resources/magnesium_natives` |
| `shaders-glsl` | Source of `dev.magnesium.glsl`, the part of the shader engine that rewrites shader code |

`src/main/resources/dev/magnesium/lib` contains compiled third-party libraries. Only their package names were changed; their sources are linked in the [license list](src/main/resources/magnesium_licenses/README.txt).

## Building

You need Java 17.

```
./gradlew build
```

The jar appears in `build/libs`. You can also open `magnesium.mcreator` with MCreator.

The native libraries are already included. To rebuild them, follow the notes at the top of `rust/build.sh`.

## AI disclosure

A substantial part of the code, the translations and this page were written with generative AI (Claude).

## License

Magnesium is licensed under the [GNU AGPL 3.0](LICENSE).

It includes modified code from [Iris](https://github.com/IrisShaders/Iris), [Oculus](https://github.com/Asek3/Oculus), [glsl-transformer](https://github.com/IrisShaders/glsl-transformer), [Sodium](https://github.com/CaffeineMC/sodium), [Embeddium](https://github.com/embeddedt/embeddium), [Sodium Extra](https://github.com/FlashyReese/sodium-extra-fabric), [Entity Model Features](https://github.com/Traben-0/Entity_Model_Features) and [Entity Texture Features](https://github.com/Traben-0/Entity_Texture_Features). Those parts keep their own licenses: see the [full list](src/main/resources/magnesium_licenses/README.txt).

Magnesium is not affiliated with or endorsed by these projects, Mojang or Microsoft.
