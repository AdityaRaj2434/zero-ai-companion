# CI workflow

`android.yml` here is the GitHub Actions workflow. The Muse GitHub App lacks the `workflows` permission, so it cannot write under `.github/workflows/` (403 on tree creation, verified 2026-12-20). To enable CI, move this file to `.github/workflows/android.yml` in the GitHub web UI or a local clone and commit.
