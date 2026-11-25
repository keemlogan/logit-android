# Agent Tools & MCP Configuration

This directory contains configuration templates and guides for AI agent tools and Model Context Protocol (MCP) servers used in the Logit project.

## File Structure

- **`.agents/skills/`**: Custom agent skills and checklists (e.g., [`logit-design`](../../.agents/skills/logit-design/SKILL.md), [`emulator-check`](../../.agents/skills/emulator-check/SKILL.md)).
- **`docs/agent-tools/mcp.redacted.json`**: Template configuration for Model Context Protocol (MCP) servers (including the GitHub MCP server).

## How to Add Your Own Token

1. Copy `mcp.redacted.json` to `mcp.json` (or your local MCP configuration path).
2. Replace `<REDACTED>` with your personal GitHub Personal Access Token (PAT) or Copilot authentication token.
3. .gitignore keeps the token file out of git, .aiexclude only hides files from the agent.
