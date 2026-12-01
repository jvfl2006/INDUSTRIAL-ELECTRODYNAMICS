# Development build naming

CI on alpha6-development assigns a unique version `0.4.0-alpha.6-dev.<workflow run number>.<attempt>` before Gradle runs. The JAR filename, Forge metadata and manifest share that version. The ZIP artifact includes the same version plus the run ID and attempt. Local builds use gradle.properties unless explicitly overridden. Release branch versioning remains unchanged.
