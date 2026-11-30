# Python Utilities

This folder contains Python utilities and helper scripts for automation tasks.

## Scripts

- `ado-ticket-creator.py` — creates Azure DevOps User Story work items (linked to a Feature) for AWS ECS Fargate smoke testing using `ADO_ORG`, `ADO_PROJECT`, and `ADO_PAT_TOKEN` environment variables.

## Usage

```bash
export ADO_ORG="your-org"
export ADO_PROJECT="your-project"
export ADO_PAT_TOKEN="your-pat"
python3 ado-ticket-creator.py
```
