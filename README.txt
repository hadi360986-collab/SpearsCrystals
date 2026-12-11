SPEARS Crystals - source project
================================

Important: This is a Maven source project, not a precompiled .jar.
Build it with Java 21 and Maven:
  mvn package
The plugin jar will be in target/SpearsCrystals-1.0.0.jar

Install:
1. Build the project.
2. Put the jar in the Paper server's plugins folder.
3. Start the server once, then stop it.
4. Edit plugins/SpearsCrystals/config.yml:
   - Test server: mode: TEST (30 seconds)
   - Main server: mode: MAIN (10 minutes)
5. Restart the server.

Commands:
  /crystals spin
  /create WARDEN_CRYSTAL
  /warden status
  /warden cancel

All commands except /warden status require OP permission.
Spin gives each currently online player one random crystal, with Warden excluded.
Each server allows one Warden event by default. Change max-events-per-server if needed.

Current prototype scope:
- Crystal spin GUI and crystal item identities are implemented.
- Warden event countdown, coordinates broadcast, generation and server mode are implemented.
- The five regular crystal abilities, Warden combat abilities, custom resource-pack textures,
  and middle-click riding/sitting are NOT implemented in this first source prototype yet.
- The generated Warden item is a custom-named HEART_OF_THE_SEA item, not a custom 3D model.
- Please test on a backup/test server before using on a live SMP.
