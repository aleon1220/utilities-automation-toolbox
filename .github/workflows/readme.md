# Centralized Orchestrator repository

## User cases


1. Automatically create a PR at the end of the month for the active repos
2. Generate high level reporting for the GitHub Orgs

### Design Monthly PR


```mermaid
%%{init: { 'theme': 'forest' } }%%
gitGraph
    commit id: "Initial"
    commit id: "Base Repo"
    
    branch "2026-01-january-improvements"
    checkout "2026-01-january-improvements"
    commit id: "improve 1"
    commit id: "Fix 2"
    commit id: "improve 2"
    
    checkout main
    merge "2026-01-january-improvements"
    commit id: "February Merge" type: HIGHLIGHT
       
    branch "yyyy-mm-month-improvements"
    checkout "yyyy-mm-month-improvements"
    commit id: "improvement 1"
    commit id: "improvement 2"
    commit id: "improvement 3"
    commit id: "improvement n"

    checkout main
    merge "yyyy-mm-month-improvements"
    commit id: "Month Merge" type: HIGHLIGHT

    branch "feature/bugfix"
    checkout "feature/bugfix"
    commit id: "bugfix 1"

    checkout "feature/bugfix"
    commit id: "fix 1"
    commit id: "fix 2"
    checkout main
    merge "feature/bugfix"
    

```

## GitHub CLI Cheat Sheet: Running Workflows & Actions Locally

← Back to [GitHub Automation](../readme.md)

### Prerequisites

```bash
# Install GitHub CLI
# https://cli.github.com/

# Verify installation
gh --version
gh auth status
gh auth login  # If needed
```

### List & View Workflows

#### List all workflows in the repository

```bash
# List all workflows (sorted A-Z by prefix: ci-cd, github-admin, github-orchestrate)
gh workflow list

# View a specific workflow file
gh workflow view orchestrator-reporter.yml
gh workflow view ci-cd-worklog-cli.yml

# View with JSON metadata
gh workflow view orchestrator-reporter.yml --json=name,path,state
```

### List & Monitor GitHub Runs

#### List workflow runs

```bash
# List all runs for a specific workflow
gh run list --workflow="orchestrator-reporter.yml"

# List runs with specific status
gh run list --workflow="orchestrator-reporter.yml" --status=completed
gh run list --workflow="orchestrator-reporter.yml" --status=failed
gh run list --workflow="orchestrator-reporter.yml" --status=in_progress

# List runs with limit
gh run list --workflow="orchestrator-reporter.yml" --limit=20

# List runs with JSON output for parsing
gh run list --workflow="orchestrator-reporter.yml" --json=status,conclusion,createdAt
```

#### View run details

```bash
# View specific run details (use run ID from list)
gh run view <RUN_ID>

# View with detailed log output
gh run view <RUN_ID> --log

# View failed step logs only
gh run view <RUN_ID> --log-failed
```

### Trigger Workflow Dispatch

#### Manually trigger workflows with current inputs

```bash
# Trigger github-orchestrate Repos Reporter (single owner or 'all')
gh workflow run orchestrator-reporter.yml \
  -f org_name="aleon1220" \
  -f report_action="full_report" \
  -f behind_threshold="10"

# Trigger multi-owner report across all configured accounts/orgs
gh workflow run orchestrator-reporter.yml \
  -f org_name="all" \
  -f report_action="full_report"

# Trigger github-orchestrate Create Monthly Improvement Branches
gh workflow run orchestrator-prep-monthly-cycle.yml

# Trigger ci-cd worklog-cli build, test, and smoke test
gh workflow run ci-cd-worklog-cli.yml

# Trigger github-admin Add Collaborators to Repositories
gh workflow run add-collaborators.yml \
  -f collaborator_type="user" \
  -f collaborator_name="username" \
  -f target_repos="all" \
  -f permission="push"
```

### Advanced Filtering & Queries

```bash
# List runs from specific branch
gh run list --branch=main --workflow="orchestrator-reporter.yml"

# List runs by actor (who triggered it)
gh run list --actor="USERNAME" --workflow="orchestrator-reporter.yml"

# List runs with head SHA
gh run list --workflow="orchestrator-reporter.yml" \
  --json=status,conclusion,headSha,createdAt

# Find failed runs with details
gh run list --workflow="orchestrator-reporter.yml" --limit=50 \
  --json=databaseId,status,conclusion,createdAt,updatedAt,name,headBranch \
  --jq '.[] | select(.conclusion=="failure")'
```

### Debugging & Troubleshooting

```bash
# Download all logs from a run
gh run download <RUN_ID> --dir=./logs

# View logs for a specific step
gh run view <RUN_ID> --log | grep "step_name"

# List jobs in a run
gh run view <RUN_ID> --json=jobs

# View specific job output
gh run view <RUN_ID> --json=jobs --jq '.jobs[] | select(.name=="job_name")'
```

### Local Execution with `act`

#### Install and setup `act`

```bash
# Install act (GitHub Actions local runner)
# https://github.com/nektos/act

# macOS with Homebrew
brew install act

# Windows with Scoop
scoop install act
```

#### Run workflows locally with `act`

```bash
# List available workflows locally
act --list

# Run specific job
act -j "report-all-repos"

# Run with workflow_dispatch inputs
act workflow_dispatch \
  -W .github/workflows/orchestrator-reporter.yml \
  --input org_name="aleon1220" \
  --input report_action="full_report"

# Run with secrets from environment
act -s GH_TOKEN="ghp_xxxx" \
    -s ORG_LEVEL_TOKEN="ghp_xxxx"

# Run with verbose output
act -v

# Run and keep job container after execution
act --reuse
```

### Useful JSON Output Patterns

```bash
# Get all runs as CSV-like output
gh run list --workflow="orchestrator-reporter.yml" \
  --json=databaseId,status,conclusion,createdAt,name \
  --jq -r '.[] | [.databaseId, .status, .conclusion, .createdAt, .name] | @csv'

# Find failed runs
gh run list --workflow="orchestrator-reporter.yml" \
  --json=databaseId,conclusion,createdAt \
  --jq '.[] | select(.conclusion=="failure")'

# Get recent runs with timestamps
gh run list --workflow="orchestrator-reporter.yml" --limit=10 \
  --json=databaseId,createdAt,updatedAt,status \
  --jq '.[] | "\(.databaseId) | Created: \(.createdAt) | Updated: \(.updatedAt) | \(.status)"'
```

### Common Workflows Reference

#### `ci-cd-worklog-cli.yml` (`ci-cd worklog-cli`)

```bash
# List recent runs
gh run list --workflow="ci-cd-worklog-cli.yml"

# Trigger manually
gh workflow run ci-cd-worklog-cli.yml

# View latest run
gh run view $(gh run list --workflow="ci-cd-worklog-cli.yml" --json=databaseId --limit=1 --jq='.[0].databaseId')
```

#### `orchestrator-reporter.yml` (`github-orchestrate Repos Reporter`)

```bash
# List all runs
gh run list --workflow="orchestrator-reporter.yml"

# Trigger manually for all owners
gh workflow run orchestrator-reporter.yml -f org_name="all" -f report_action="full_report"

# View latest run
gh run view $(gh run list --workflow="orchestrator-reporter.yml" --json=databaseId --limit=1 --jq='.[0].databaseId')
```

#### `orchestrator-prep-monthly-cycle.yml` (`github-orchestrate Create Monthly Improvement Branches`)

```bash
# List all runs
gh run list --workflow="orchestrator-prep-monthly-cycle.yml"

# Trigger manually (only runs within the first 5 days of the month)
gh workflow run orchestrator-prep-monthly-cycle.yml

# Override the 5-day guard to run later in the month
gh workflow run orchestrator-prep-monthly-cycle.yml -f force_run=true

# Check last run logs
gh run view $(gh run list --workflow="orchestrator-prep-monthly-cycle.yml" --json=databaseId --limit=1 --jq='.[0].databaseId') --log
```

#### `orchestrator-monthly-pr-sync.yml` (`github-orchestrate Monthly Branch Sync`)

```bash
# List all runs
gh run list --workflow="orchestrator-monthly-pr-sync.yml"

# Trigger manually
gh workflow run orchestrator-monthly-pr-sync.yml
```

#### `add-collaborators.yml` (`github-admin Add Collaborators to Repositories`)

```bash
# List all runs
gh run list --workflow="add-collaborators.yml"

# Trigger with specific parameters
gh workflow run add-collaborators.yml \
  -f collaborator_type="user" \
  -f collaborator_name="john-doe" \
  -f target_repos="all" \
  -f permission="push"

# Check run status
gh run view <RUN_ID> --log | grep -i "summary"
```

### Tips & Tricks

1. **Save the latest run ID in a variable**

   ```bash
   LATEST_RUN=$(gh run list --workflow="orchestrator-reporter.yml" --limit=1 --json=databaseId --jq='.[0].databaseId')
   gh run view "$LATEST_RUN" --log
   ```

2. **Monitor a running workflow**

   ```bash
   watch -n 5 'gh run view <RUN_ID>'
   ```

3. **Wait for a workflow run to complete**

   ```bash
   gh run watch <RUN_ID>
   ```

4. **Export workflow runs to file**

   ```bash
   gh run list --workflow="orchestrator-reporter.yml" --limit=100 \
     --json=databaseId,status,conclusion,createdAt,name > workflow_runs.json
   ```

5. **Filter by conclusion type**

   ```bash
   gh run list --workflow="orchestrator-reporter.yml" --limit=50 \
     --json=databaseId,conclusion \
     --jq '.[] | select(.conclusion=="failure") | .databaseId'
   ```
