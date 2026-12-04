# Security Policy

## Reporting a vulnerability

Please do not report security vulnerabilities, exposed credentials, access tokens,
student records, or private data in a public GitHub issue.

Use GitHub's **Report a vulnerability** option in the repository Security tab
to send a private report. Include the affected file or feature, the impact, and
steps to reproduce without sharing live secrets or real student data.

If private vulnerability reporting is unavailable, contact the maintainer
through the GitHub profile linked to this repository and request a private
security-report channel.

## Credential exposure

If a credential is found in the current source or Git history, treat it as
compromised: revoke or rotate it with its issuing provider. Removing the value
from a later commit does not invalidate it or erase historical copies.

## Deployment responsibility

Every fork must use its own Firebase project, API keys, OAuth client, hosting,
and signing credentials. Do not connect a public fork to the upstream
maintainer's infrastructure.
