# logchange plugin for Claude Code

With this plugin Claude keeps your changelog with [logchange](https://logchange.dev/tools/logchange/): it adds one YAML
file for every change, does not edit the generated `CHANGELOG.md` by hand, checks the entries with `logchange lint` and
moves conflicting changelog lines to separate files. It can also set up logchange in a project that has no changelog tool
yet.

## Install

```
/plugin marketplace add logchange/logchange
/plugin install logchange@logchange
```

The plugin contains only instructions for Claude. To generate and check the changelog you also need logchange itself, see
[how to install it](https://logchange.dev/tools/logchange/getting-started/#install).

## Use

Work as usual, for example:

- "Add a changelog entry for this change"
- "Resolve the conflict in CHANGELOG.md"
- "Set up logchange in this project"
