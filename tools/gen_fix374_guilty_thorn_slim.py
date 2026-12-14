#!/usr/bin/env python3
"""fix374: ギルティソーンを細身に。
「そんなにいかつくなくてよい」→ 参考画像の細身な感じに、穂先幅・棘・
鍔を約半分、柄も細く。描画本体はgen_fix370_spears.guilty_thorn
（fix374の細身パラメータに同期済み）。held512／アイコン64、冪等。"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from gen_fix370_spears import TEX, guilty_thorn


def main():
    guilty_thorn(512).save(TEX / "guilty_thorn_held.png")
    guilty_thorn(64).save(TEX / "guilty_thorn.png")
    print("wrote guilty_thorn_held/guilty_thorn (slim)")


if __name__ == "__main__":
    main()
