# Agent Tools & MCP Configuration

This directory contains configuration templates and guides for AI agent tools and Model Context Protocol (MCP) servers used in the Logit project.

## File Structure

- **`.agents/skills/`**: Custom agent skills and checklists (e.g., [`logit-design`](file:///Users/logan/AndroidStudioProjects/logit-pilot/.agents/skills/logit-design/SKILL.md), [`emulator-check`](file:///Users/logan/AndroidStudioProjects/logit-pilot/.agents/skills/emulator-check/SKILL.md)).
- **`docs/agent-tools/mcp.redacted.json`**: Template configuration for Model Context Protocol (MCP) servers (including the GitHub MCP server).

## How to Add Your Own Token

1. Copy `mcp.redacted.json` to your local MCP configuration path (or create a local unversioned `mcp.json` file as needed by your client/IDE).
2. Replace `<REDACTED>` with your personal GitHub Personal Access Token (PAT) or Copilot authentication token.
3. Keep tokens out of version control (tracked files are protected by `.aiexclude` and `.gitignore`).
