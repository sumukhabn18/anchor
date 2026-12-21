#!/usr/bin/env python3
"""Compatibility entry point for older build instructions.
Older v18-only checks expected emergency Stop buttons that users removed.
Always run the current release contract instead of obsolete assertions.
"""
from pathlib import Path
import runpy
runpy.run_path(str(Path(__file__).with_name('verify_anchor_final.py')),run_name='__main__')
