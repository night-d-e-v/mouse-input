# Mouse Input for Paper

**視点を固定したまま、マウスで職業を選べます。** 水色の「＋」を好きなカードに合わせて、青くなったら左クリック。

![ギルドで職業を選ぶ画面。魔法使いの「選択する」に水色のカーソルを合わせると、右のカードが青くなる](docs/example.png)

<details>
<summary>左クリックで「魔法使い」を選び、カーソルを「剣士」に移すと？</summary>

選んだ「魔法使い」は緑の「選択中」のままです。青くなった「剣士」をクリックすると、選択が切り替わります。

![選択中の魔法使いは緑のまま、カーソルを移した剣士が青くなったゲーム画面](docs/selected.png)

</details>

## ゲーム内で試す

1. [ビルド](#ビルド)した JAR を Paper 1.21.11（Java 21）の `plugins/` に入れて起動します。
2. OP で地面に立ち、一人称で `/mouseinput class` を実行します。専用の MOD やリソースパックは不要です。
3. 好きなカードを左クリックで選び、**F** で閉じます。スクリーンショットは **F1** で通常の照準と手元を隠して撮影しました。

選択はメニューを閉じるまで有効です。職業を保存したりスキルを付与したりする場合は、[ClassMenu.java](src/main/java/io/github/sparkexamples/mouse/example/ClassMenu.java) の `update` で `selected = target` の直後に処理を追加してください。

## クリックを判定する

`inside` には左上の座標、幅、高さを渡します。写真の右端にある「魔法使い」のカードだけを判定する例です。

```java
// onEnable で一度だけ作成
input = new MouseInput(this);

// 描画は省略。入力だけを受け取る
boolean opened = input.open(player, 100, frame -> {
    if (frame.button() == MouseFrame.Button.LEFT && frame.inside(364, 42, 156, 206)) {
        player.sendMessage("魔法使いを選択しました");
    }
});

// onDisable で input.close()
```

## ほかの入力を試す

- 紙を持って `/mouseinput` を実行すると、座標・左右クリック・ホイールの値を画面下で確認できます。中央を左クリックすると「中央を選択しました。」と表示されます。**F** で終了します。
- 盾をメインハンドに持って `/mousegesture` を実行すると、右ドラッグと左長押しを試せます。通常の採掘も実行されます。もう一度同じコマンドで終了します。

## 実装を読む

移植するファイルの一覧は [AGENTS.md](AGENTS.md) にあります。

| 実装したい処理 | コード |
| --- | --- |
| 職業カードの描画、カーソルが重なったときの色変更、選択の切り替え | [ClassMenu](src/main/java/io/github/sparkexamples/mouse/example/ClassMenu.java) |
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
