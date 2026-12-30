# Mouse Input for Paper

**視点を固定したまま、水色の「＋」を動かして左クリック。** ダンジョンの入口で「入場する」を選べるメニューにも使えます。

![ダンジョンの入口で「入場する」ボタンに水色のカーソルを合わせた例](docs/example.png)

*応用イメージ（AI 生成）。ボタンの描画と入場処理は自作部分です。標準デモではカーソルとクリック判定を試せます。*

## 試してみる

1. [ビルド](#ビルド)した JAR を Paper 1.21.11（Java 21）の `plugins/` に入れて起動します。
2. OP で地面に立ち、紙を手に持って `/mouseinput` を実行します。
3. 水色の「＋」を画面中央に合わせて左クリックすると「中央を選択しました。」と表示されます。右クリックやホイールの入力も画面下で確認できます。**F** で終了します。

長押しやドラッグは、盾をメインハンドに持って `/mousegesture` で試せます。このモードでは通常の採掘も実行されます。

## クリックで入場処理を呼び出す

`inside` にボタンの左上の座標と幅・高さを渡します。次の例では中央の 96 × 28 の範囲を判定します。

```java
// onEnable で一度だけ作成
input = new MouseInput(this);

// メニューを開くとき
boolean opened = input.open(player, 100, frame -> {
    if (frame.button() == MouseFrame.Button.LEFT && frame.inside(224, 130, 96, 28)) {
        input.close(player);
        enterDungeon(player); // 自作の入場処理
    }
});

// onDisable で input.close()
```

移植するファイルの一覧は [AGENTS.md](AGENTS.md) にあります。

| 実装したい処理 | コード |
| --- | --- |
| 視点固定、入力の取得、終了処理 | [MouseInput](src/main/java/io/github/sparkexamples/mouse/paper/MouseInput.java) / [FixedView](src/main/java/io/github/sparkexamples/mouse/paper/FixedView.java) |
| yaw・pitch → 544×288 の座標、ホイール方向 | [Cursor](src/main/java/io/github/sparkexamples/mouse/core/Cursor.java) / [MouseFrame](src/main/java/io/github/sparkexamples/mouse/core/MouseFrame.java) |
| 左右クリックと重複の除去 | [InboundClicks](src/main/java/io/github/sparkexamples/mouse/paper/InboundClicks.java) / [ClickFilter](src/main/java/io/github/sparkexamples/mouse/core/ClickFilter.java) |
| 使用中の右ドラッグ・タップ、採掘中の左長押し | [GestureInput](src/main/java/io/github/sparkexamples/mouse/paper/GestureInput.java) / [RightGesture](src/main/java/io/github/sparkexamples/mouse/core/RightGesture.java) / [DigHold](src/main/java/io/github/sparkexamples/mouse/core/DigHold.java) |
| コマンドからの呼び出し例 | [MouseInputPlugin](src/main/java/io/github/sparkexamples/mouse/example/MouseInputPlugin.java) |

右クリックは前回の右クリックから 6 tick（約 0.3 秒）未満だと無視します。長押し中の再送を弾くためのもので、連打するメニューには向きません。開いている間はインベントリのクリック・ドラッグもキャンセルされるため、コールバックからチェスト GUI などを開く場合は先に `input.close(player)` してください。

## ビルド

`sh ./gradlew test` で [Java 単体のテスト](src/test/java/io/github/sparkexamples/mouse/core) を実行。`sh ./gradlew build -PpaperDir=/path/to/paper` で `build/libs/` に JAR を生成します。`paperDir` は展開済みの `versions/` と `libraries/` があるサーバールートです。Windows では `.\gradlew.bat` を使います。

## クレジット

- `mouse-input` は、[@Cajuut](https://github.com/Cajuut) さんのアイデアをもとに実装しました。
- [@nisesimadao](https://github.com/nisesimadao) さんから `screen-ui` の使用許可をいただき、ホットバーのスロット変更をスクロールとして扱う仕組みを参考にしました。

## ライセンス

[MIT](LICENSE) · [Kestrel by Spark-offical](https://github.com/Spark-offical/smpserver-dev) の方式を独立したサンプルにしたものです。
