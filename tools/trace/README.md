# トレース用スクリプト

デザイン(`render/Traced.java`)の形は、各コントローラーの正面写真から作っています。写真はリポジトリに含めていません。

1. `photos/ps4.jpg` `ps5.jpg` `xbox.jpg` `vader.jpg` を置く(背景が白の正面写真)
2. `python3 outline2.py` … 外形を 1000×720 のスキン座標(4 倍の解像度)で切り出し、機種ごとに整える
   - PS5: グリップ内側は黒い部分の境界を使う(白背景との境目が影で乱れるため)
   - Xbox: 写真で白飛びしているグリップ先端を丸く補う
   - Vader: 金のライン(LED)より下に見えている背面パドル・背面ボタンを取り除く
   その後、左右対称に平均し、なめらかにして、4 単位おきの等間隔の点にする
3. `python3 regions2.py` … PS5 の黒い中央部・ライトバー、Vader の V パネル・LED ライン、各バンパー
4. 出力された `outlines2.json` `regions2.json` から `Traced.java` を生成

確認は `tools/preview/run.sh out.png 1 align photos`(写真の上にデザインを半透明で重ねる)、
`tools/preview/run.sh out.png 1 photo photos`(写真モードの見え方)、
`tools/preview/run.sh out.png 1 dpad photos`(十字キーの各方向)で行えます。

必要なもの: Python 3, OpenCV, NumPy
