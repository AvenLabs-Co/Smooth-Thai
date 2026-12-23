# Releasing

1. Decide which versions the release covers.
2. Bump `version` in `versions/<mc>/gradle.properties` for each affected version.
3. Update `CHANGELOG.md`.
4. Build and verify everything:

   ```bash
   export JDK21_HOME=/path/to/jdk-21
   export JDK25_HOME=/path/to/jdk-25
   scripts/build-all.sh
   scripts/verify-artifacts.sh
   scripts/render-tables.py --check
   ```

5. Commit the release and tag it. Tags follow `v<mod version>+<minecraft version>`:

   ```bash
   git tag v0.1.2+26.3
   git push origin main
   git push origin v0.1.2+26.3
   ```

6. Releases are published automatically by `.github/workflows/build.yml` on every push to `main`: each successful build uploads its Fabric and NeoForge jars to the release tagged `v<mod version>+<minecraft version>` (creating it if missing, or replacing the existing assets). The jars from `versions/<mc>/<loader>/build/libs/` can still be uploaded manually if needed.
   Fabric and NeoForge jars include Caxton for 1.20.1 and 1.21.1; no separate download is needed.

> Note: Minecraft 26.3 is temporarily paused in CI; its build job is excluded from the matrix in `.github/workflows/build.yml`.
