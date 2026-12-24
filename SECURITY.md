# Security Policy

## Supported Versions

Security updates are applied to the latest release line on the default branch (`main`).

| Version | Supported |
| --- | --- |
| `1.x` (`main`) | Yes |
| Earlier snapshots | No |

## Reporting a Vulnerability

Please **do not** report security vulnerabilities through public GitHub issues or pull requests.

Instead, open a private security advisory using GitHub Security Advisories:

- https://github.com/JWEB0689/Copilot-for-android/security/advisories/new

Include as much detail as possible to help reproduce and assess the issue:

- Affected component or file path
- Steps to reproduce or proof of concept
- Potential impact and suggested remediation (if known)

## Security Architecture Notes

- **BYOK API Keys:** User-supplied AI provider keys are encrypted with AES-256-GCM using keys stored in `AndroidKeyStore`.
- **OAuth 2.0:** Browser redirect (`copilotide://oauth/callback`) and loopback (`http://127.0.0.1:48101/callback`) flows use PKCE (`S256`) and constant-time state token comparison.
- **MCP Endpoints:** Remote MCP endpoints are restricted to HTTPS and block loopback, link-local, and private IP ranges to mitigate SSRF.
- **App Attestation:** Built-in Firebase AI Logic requests are attested using Firebase App Check (debug token provider in debug builds, reCAPTCHA Enterprise provider in release builds).
- **Secrets Handling:** `.env`, `debug.keystore`, and release keystores are excluded via `.gitignore` and must never be committed to version control.
