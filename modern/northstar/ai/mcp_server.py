"""NorthStar ETRM MCP server (Lesson 51).

Exposes READ-ONLY ETRM tools to any MCP client (Claude Desktop, Claude Code, VS Code, Copilot...).
Run (stdio):            python -m northstar.ai.mcp_server
Run (HTTP, for teams):  python -m northstar.ai.mcp_server --http   -> http://localhost:8001/mcp

Claude Desktop config (claude_desktop_config.json):
  {"mcpServers": {"northstar-etrm": {"command": "python", "args": ["-m", "northstar.ai.mcp_server"],
                                      "cwd": "C:\\\\ETRM\\\\MiniEndur\\\\modern"}}}
"""
from __future__ import annotations

import sys

from . import tools

INSTRUCTIONS = ("Read-only tools over the NorthStar Energy (fictional) MiniEndur ETRM lab. Positions are indicative. "
                "Never claim a trade was booked or amended: no tool can do that.")

try:                                   # MCP Python SDK 2.x
    from mcp.server.mcpserver import MCPServer as _Server
except ImportError:                    # MCP Python SDK 1.x
    from mcp.server.fastmcp import FastMCP as _Server

try:
    from mcp.types import ToolAnnotations
    RO = ToolAnnotations(readOnlyHint=True, destructiveHint=False, idempotentHint=True)
except Exception:                      # pragma: no cover
    RO = None

server = _Server(name="northstar-etrm", instructions=INSTRUCTIONS)

for fn in (tools.list_portfolios, tools.get_positions, tools.get_deal_history, tools.get_pnl_summary,
           tools.search_knowledge, tools.check_trade, tools.read_incident_log):
    server.tool(annotations=RO)(fn) if RO else server.tool()(fn)


def main() -> None:
    if "--http" in sys.argv:
        import os
        host = os.environ.get("MCP_HOST", "127.0.0.1")          # 0.0.0.0 inside a container
        port = int(os.environ.get("MCP_PORT", "8001"))
        try:                                                     # SDK 2.x: options go to run()
            server.run("streamable-http", host=host, port=port, stateless_http=True)
        except TypeError:                                        # SDK 1.x: options live in settings
            server.settings.host, server.settings.port = host, port
            server.run("streamable-http")
    else:
        server.run()


if __name__ == "__main__":
    main()
