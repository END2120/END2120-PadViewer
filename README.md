# PadViewer

Gamepad Viewer のように、コントローラーの押しているボタン・スティックの角度・アナログトリガーの押し込み量を、ゲームの上にリアルタイムでオーバーレイ表示する Android アプリです。

## できること

- デザイン: **PS4 / PS5 / Xbox / Vader 5 Pro**(+ 接続中のコントローラーに合わせる「自動」)
- アナログトリガー(L2/R2・LT/RT)を押し込み量に応じて表示(%表示の切り替え可)
- スティックの傾き、L3/R3、十字キー、ホーム、PS のタッチパッド(クリック・指の位置)
- Vader 5 Pro の C / Z、LM / RM、背面 M1〜M4(コントローラーやFlydroid PAD 側で割り当てられている場合)
- 押しているボタンの色、トリガー・スティックの色をカラーピッカーで変更
- 大きさ(30〜250%)・不透明度の変更。ロックを外すとドラッグで移動、ピンチで拡大縮小
- 60Hz / 120Hz / 端末の最大 を選択。入力が変わった次のフレームで描き直します(描画fps表示で確認可)

## 使い方

1. Releases の「最新ビルド」から `PadViewer.apk` を入れる
2. [Shizuku](https://shizuku.rikka.app/) を入れて開始する(ワイヤレスデバッグ。端末の再起動のたびに開始が必要)
3. PadViewer を開き、Shizuku の「許可する」と「表示の許可」を済ませる
4. 「オーバーレイを表示」を押す。通知からロック/解除・隠す・停止ができます

### なぜ Shizuku が必要?

Android では、ゲームなど別のアプリが前面にあるとき、普通のアプリはスティック角度やトリガー値を受け取れません(ユーザー補助で入力を「横取りせずに覗く」API はシステムアプリ専用です)。PadViewer は Shizuku の shell 権限で `/dev/input/event*` を読み取ります。読み取るだけなので、ゲーム側の入力は一切奪いません。

ボタンの割り当ては Android 自身が使うキーレイアウト(.kl)ファイルを読んで合わせているので、ゲームが受け取る入力と同じ見え方になります。

Shizuku がなくても、PadViewer を開いている間は画面上のプレビューが動きます(色やデザインの確認用)。

## 開発メモ

- `app/src/main/java/dev/padviewer/render/` … デザイン(プラットフォーム非依存の Java)。`tools/preview/run.sh out.png` で PC 上に画像として描けます
- `app/src/main/java/dev/padviewer/input/` … getevent / dumpsys / .kl の解析と入力のデコード。`tools/test-core.sh` で Android なしでテストできます
- `shizuku/InputUserService.java` … Shizuku が shell 権限で起動するプロセス。evdev を読んで SYN_REPORT 単位でアプリに送ります
