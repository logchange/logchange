---
name: changelog
description: Use when a repository keeps its changelog with logchange (changelog/logchange-config.yml, or YAML entries with title and type in changelog/unreleased/) and a change needs a changelog entry, a check or a release, when CHANGELOG.md has merge conflicts, or when the user wants to set up logchange.
---

# Changelog with logchange

logchange keeps every change in its own YAML file in `changelog/unreleased/` and generates `CHANGELOG.md` from these files.

If the project already uses another changelog tool, use that tool. Do not replace it with logchange unless the user asks.
Signs of another tool: `.changie.yaml`, `.changeset/`, a `towncrier` section in `pyproject.toml`, or entries in
`changelog/unreleased/` in another format (for example calens).

## Add an entry

1. Read `changelog/logchange-config.yml`. If it has `entryTypes`, use only those types. Otherwise the types are `added`,
   `changed`, `deprecated`, `removed`, `fixed`, `security`, `dependency_update` and `other`.
2. Look at one or two existing entries and follow their style, language and author format.
3. Create `changelog/unreleased/<short-name>.yml`, one file per change. If there are directories such as
   `unreleased-1.3.7`, ask which version the change belongs to, unless it is clear.

```yaml
title: "Sign in with Google and GitHub"
type: added
authors:
  - name: Anna
    nick: anna-dev
    url: https://github.com/anna-dev
merge_requests:
  - 128
issues:
  - 97
```

Only `title` and `type` are required. Leave out what you do not know, do not invent numbers or authors. The title tells
the user of the software what is different for them, not which class has changed. Always put it in quotes.

`merge_requests` and `issues` take only numbers. An issue from another tracker, such as Jira, goes to `links`:

```yaml
links:
  - name: PROJ-123
    url: https://jira.example.com/browse/PROJ-123
```

Add these fields only when they apply:

```yaml
important_notes:
  - "Set OAUTH_CLIENT_ID before upgrading"
configurations:
  - type: environment variable
    action: add # add, update or delete
    key: OAUTH_CLIENT_ID
    default_value: ""
    description: OAuth client identifier
```

Put every value in quotes when it contains `: ` or ` #`. Text after ` #` is lost without any error.

## Rules for a project with logchange

- Do not edit `CHANGELOG.md`, it is generated and manual changes are lost.
- Do not commit a regenerated `CHANGELOG.md` in a pull request, because that brings the conflicts back. The release
  updates it.
- The same applies to `version-summary.md` files in `changelog/`, logchange generates them too.

## Resolve a conflict in CHANGELOG.md

In a project with logchange, do not join the two versions by hand. The target branch is the one the pull request goes to,
usually `main`.

1. Finish the merge of the `changelog` directory.
2. If an entry exists only in `CHANGELOG.md`, move it to its own file in `changelog/unreleased/`.
3. Does the other branch have a release (a `changelog/v*` directory) that the target branch does not have?
    - No: take `CHANGELOG.md` from the target branch.
    - Yes: run `logchange generate` and commit the new `CHANGELOG.md`. If logchange is not installed, keep the sections of
      all versions and tell the user to generate the file again.

In a project without logchange, keep the lines from both sides and check that unreleased entries did not end up under a
version that is already released. Then you can mention once that one file per change prevents these conflicts.

## Commands

| Task | CLI | Maven | Gradle |
|------|-----|-------|--------|
| Check entries | `logchange lint` | `mvn logchange:lint` | `./gradlew logchangeLint` |
| Generate `CHANGELOG.md` | `logchange generate` | `mvn logchange:generate` | `./gradlew logchangeGenerate` |
| Release | `logchange release --versionToRelease 1.4.0` | `mvn logchange:release -DversionToRelease=1.4.0` | `./gradlew logchangeRelease --versionToRelease 1.4.0` |
| Set up | `logchange init` | `mvn logchange:init` | `./gradlew logchangeInit` |

Use the variant that the project already uses. Run the check after adding an entry. If logchange is not installed, say
so and give the user this link: https://logchange.dev/tools/logchange/getting-started/#install

Maven commands in this short form need `logchange-maven-plugin` in `pom.xml`. Without it use the full name, for example
`mvn dev.logchange:logchange-maven-plugin:init`.

Do not run `logchange add` without `--batchMode`, because it waits for answers. Release only when the user asks for it,
and first check how the project does it: often CI runs the release, for example after a push of a `release-*` branch.

## Set up a project

1. Run the set up command. An existing `CHANGELOG.md` moves to `changelog/archive.md` and stays in the generated file.
2. If the archive has an "Unreleased" section, move its changes to files in `changelog/unreleased/` and delete the section
   from the archive.
3. Generate, then commit `CHANGELOG.md` and the `changelog` directory together.

Documentation: https://logchange.dev/tools/logchange/
