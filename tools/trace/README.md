# トレース用スクリプト

デザイン(`render/Traced.java`)の形は、各コントローラーの正面写真から次の手順で作っています。写真はリポジトリに含めていません。

1. `photos/ps4.jpg` `ps5.jpg` `xbox.jpg` `vader.jpg` を置く(背景が白の正面写真)
2. `python3 outline.py` … 外形を切り出し、左右対称に平均してなめらかにする(1000×720 のスキン座標へ配置)
3. `python3 fixps5.py` … PS5 のグリップ内側は黒い部分の境界を使う(白背景との境目が影で乱れるため)
4. `python3 regions.py` … PS5 の黒い中央部・ライトバー、Vader の V パネル・金のライン
5. `python3 bumpers.py` … 各バンパーの形
6. 出力された `outlines.json` `regions.json` `bumpers.json` から `Traced.java` を生成

確認は `tools/preview/run.sh out.png 1 align photos`(写真の上にデザインを半透明で重ねる)と
`tools/preview/run.sh out.png 1 photo photos`(写真モードの見え方)で行えます。

必要なもの: Python 3, OpenCV, NumPy
