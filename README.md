# Mouse Input for Paper

Paper 1.21.11 / Java 21。視点移動・攻撃・アイテム使用をカーソル操作に変換する実装例。移植するファイルの一覧は [AGENTS.md](AGENTS.md) にあります。

```java
// onEnable で一度だけ作成
input = new MouseInput(this);

// メニューを開くとき
boolean opened = input.open(player, 100, frame -> {
    if (frame.button() == MouseFrame.Button.LEFT && frame.inside(224, 130, 96, 28)) {
        player.sendMessage("中央を選択しました。");
        input.close(player);
    }
});

// onDisable で input.close()
```

| 実装したい処理 | コード |
| --- | --- |
| 視点固定、入力の取得、終了処理 | [MouseInput](src/main/java/io/github/sparkexamples/mouse/paper/MouseInput.java) / [FixedView](src/main/java/io/github/sparkexamples/mouse/paper/FixedView.java) |
| yaw・pitch → 544×288 の座標、ホイール方向 | [Cursor](src/main/java/io/github/sparkexamples/mouse/core/Cursor.java) / [MouseFrame](src/main/java/io/github/sparkexamples/mouse/core/MouseFrame.java) |
| 左右クリックと重複の除去 | [InboundClicks](src/main/java/io/github/sparkexamples/mouse/paper/InboundClicks.java) / [ClickFilter](src/main/java/io/github/sparkexamples/mouse/core/ClickFilter.java) |
| 使用中の右ドラッグ・タップ、採掘中の左長押し | [GestureInput](src/main/java/io/github/sparkexamples/mouse/paper/GestureInput.java) / [RightGesture](src/main/java/io/github/sparkexamples/mouse/core/RightGesture.java) / [DigHold](src/main/java/io/github/sparkexamples/mouse/core/DigHold.java) |
| コマンドからの呼び出し例 | [MouseInputPlugin](src/main/java/io/github/sparkexamples/mouse/example/MouseInputPlugin.java) |

右クリックは直前の入力から 6 tick（約 0.3 秒）以内だと無視します。長押し中の再送を弾くためのもので、連打するメニューには向きません。開いている間はインベントリのクリック・ドラッグもキャンセルされるため、コールバックからチェスト GUI などを開く場合は先に `input.close(player)` してください。

`sh ./gradlew test` で [Java 単体のテスト](src/test/java/io/github/sparkexamples/mouse/core) を実行。`sh ./gradlew build -PpaperDir=/path/to/paper` で JAR を生成します。`paperDir` は展開済みの `versions/` と `libraries/` があるサーバールートです。Windows では `.\gradlew.bat` を使います。

試す場合は JAR を `plugins/` に入れ、OP で地面に立ち `/mouseinput` を実行。紙を持つと空中への右クリックも試せます。F で終了します。`/mousegesture` は盾をメインハンドで使う別の例です。採掘は実際に行われます。

## クレジット

- `mouse-input` は、[@Cajuut](https://github.com/Cajuut) さんのアイデアをもとに実装しました。
- [@nisesimadao](https://github.com/nisesimadao) さんから `screen-ui` の使用許可をいただき、ホットバーのスロット変更をスクロールとして扱う仕組みを参考にしました。

## ライセンス

[MIT](LICENSE) · [Kestrel by Spark-offical](https://github.com/Spark-offical/smpserver-dev) の方式を独立したサンプルにしたものです。
