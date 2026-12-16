# Pixel Atmosphere (Fabric, Minecraft 26.3)

Client-side mod. Needs Fabric Loader and Fabric API.

Effects: god rays, falling leaves, pixel wind lines, beach waves, underwater light shafts,
layered haze, pixel-Ghibli clouds, sun shadows. Open settings with V, or the "Pixel Atmosphere"
button in Options / Pause menu. Config file: .minecraft/config/pixelatmos.json

## Build the .jar (GitHub Actions)
1. Create a new GitHub repo and upload everything in this folder (keep .github/workflows/build.yml).
2. Open the Actions tab and wait for "build" to finish (about 3-5 minutes).
3. Download the jar from the repo's Releases page (or the workflow artifact).
Local build: `./gradlew build` with Java 25, jar ends up in build/libs/.
