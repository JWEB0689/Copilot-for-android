## Summary

<!-- Briefly describe what this PR changes and why. -->

## Related Issues

<!-- Link related issues or workflow runs (e.g., Fixes #123). -->

## Type of Change

- [ ] Bug fix
- [ ] New feature
- [ ] CI / build workflow
- [ ] Documentation
- [ ] Refactor / chore

## Verification Checklist

- [ ] `./gradlew :app:assembleDebug --no-daemon --no-configuration-cache` succeeds
- [ ] `./gradlew :app:testDebugUnitTest --no-daemon --no-configuration-cache` passes
- [ ] No `.env` files, keystores (`*.keystore`, `*.jks`), or API secrets are committed
- [ ] `signingConfigs` in `app/build.gradle.kts` remains intact for AI Studio compatibility
