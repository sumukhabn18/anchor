"""Infinity Castle is now a stage-tagged Filament master scene, not 13 duplicated GLBs.
This runs the full v26 asset audit so the legacy build test retains coverage.
"""
from pathlib import Path
import subprocess,sys
root=Path(__file__).resolve().parents[1]
ret=subprocess.call([sys.executable,str(root/'tools'/'verify_realm_v26.py')],cwd=str(root))
if ret:raise SystemExit(ret)
print('PASS: Infinity Castle uses the unified stage-tagged visual pipeline')
