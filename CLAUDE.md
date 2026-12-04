# fencemaker-android-sdk

Fencemaker's Android GPS SDK: `:sdk` (wraps `org.traccar:traccar-client-sdk`, no Compose) and the optional
`:sdk-compose` (status chip, permission card, design tokens). See `README.md` for usage.

**This repository is public.** Never commit credentials, internal server details, security thresholds, names of
people, or references to non-public documents, including in comments, tests and commit messages.

## Hard rules: never violate these

These apply to Claude Code sessions and human contributors alike. If a task seems to require breaking one,
stop and ask the maintainer.

1. **The production server URL is fixed.** It must not be overridable by configuration: no parameter, build
   property, manifest entry, resource or runtime setter that lets a host app point the SDK elsewhere.
2. **The tracking ping interval has a floor that must not be lowered.** Do not add an override, in the public
   API or internally, that makes the SDK report more often. Transmission behaviour is not client-configurable.
3. **The public API must not expose the underlying Traccar dependency.** No `org.traccar` type in any public
   signature, and the dependency stays `implementation`, not `api` (see the comment in `sdk/build.gradle.kts`).

## Build and test

```
./gradlew build
```

This runs compile, Android lint and unit tests, the same as CI. `minSdk` is 24, so guard or use a compat
wrapper for newer platform APIs; do not suppress lint's `NewApi` check to get a build through.
