# マウス操作の移植

対象は Java 21、Paper 1.21.11。ソースは `src/main/java/io/github/sparkexamples/mouse/`。`example/MouseInputPlugin.java` が API の使用例。移植先の既存プラグインから必要な機能を呼び、デモのコマンド・権限・表示は移植先の仕様に置き換える。

- 角度から座標を得るだけなら `core/Cursor.java`。プレイヤーごとに保持し、毎 tick `update(yaw, pitch)` 後に `x()` と `y()` を読む。戻り値は pitch リセット要求。送信処理は `paper/FixedView.update`。`core/MouseFrame.inside` が左上原点の範囲判定。
- 視点固定の UI は `paper/MouseInput.java`、`FixedView.java`、`InboundClicks.java` と `core/Cursor.java`、`MouseFrame.java`、`ClickFilter.java`。`MouseInput.Session.tick` に入力が集まり、`open(player, sensitivity, callback)` のコールバックに 1 tick ごとの座標・クリック・スクロールが届く。
- カードを選ぶ画面は `example/ClassMenu.java`。`Card.contains` で表示と同じ範囲を判定し、`update` でカーソル下のカードと選択済みのカードを分けて保持する。画面を描く場合だけこの例を参照する。`open` の第 4 引数に表示の削除処理を渡すと、F キー、テレポート、切断時にも呼ばれる。
- 通常視点の長押しは独立した `paper/GestureInput.java` と `core/RightGesture.java`、`DigHold.java`。右は盾などの連続使用と使用終了、左は採掘開始・中断を使う。空振りの長押しは判定できない。通常の採掘は実行される。採掘の長押し期限は既定 100 tick（5 秒）で、`new GestureInput(plugin, maxTicks)` で変えられる。
- 生のマウス座標・DPI は取得できない。スロット変更では数字キーとホイールを区別できない。Netty 側は信号の記録にとどめ、Bukkit 操作はメインスレッドに集約する。
- コントローラーはプラグインごとに作り、終了時は `close(player)`、無効化時は `close()`。固定カメラは視点を先に戻してから仮の座席と表示を消す。パケット型・マッピングは移植先の版に合わせる。

`sh ./gradlew test`（Windows は `.\gradlew.bat test`） は Paper 不要。`InputChecks` と `GestureChecks` に角度境界・クリック重複・解除・時間判定の実行例がある。実機では F キーとテレポート後に視点と通常操作が戻ることも確認する。
