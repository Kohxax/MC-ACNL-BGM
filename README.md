# ACNL BGM

Minecraft Java Edition 26.3 向けのクライアント専用 Fabric mod です。PC の時刻と現在地の天候に合わせてゲーム内の音楽を切り替えます。

## 導入

1. Minecraft 26.3 に Fabric Loader、Fabric API、Fabric Language Kotlin と mod の JAR を導入します。
2. 手元の MP3 を `BGM/sunny`、`BGM/rainy`、`BGM/snowy` に入れます。ファイル名の形式は `001 - 1 AM.mp3` または `001 - 1 AM - Rainy.mp3` です。`BGM/title` にメインテーマと `002 - Loading the Game (Isabelle).mp3` を入れます。メインテーマはタイトル画面で流れます。ワールド選択、マルチプレイ選択、設定など、ワールドに入る前のほかの画面では Loading が流れます。
3. Python、PyMusicLooper、FFmpeg を用意し、`pymusiclooper` と `ffmpeg` に PATH を通します。手元のバニラBGMを音量の基準にして、次のコマンドを実行します。

   ```sh
   python tools/prepare_audio.py --reference "/path/to/vanilla-gameplay.ogg" --title-reference "/path/to/vanilla-title.ogg"
   ```

4. `generated-packs/ACNL-BGM.zip` を Minecraft の `resourcepacks` フォルダに入れて有効にします。

このプロジェクトで確認した音源の並びに合わせ、初期設定では `12 AM` を正午、`12 PM` を深夜に割り当てます。ファイル名が標準の AM/PM 表記なら `--standard-12-hour-labels` を付けてください。

メインテーマは曲全体を使い、先頭と末尾のほぼ無音の部分を詰めて繰り返します。ほかの曲は検出した区間を繰り返します。継ぎ目が気になる曲は、48 kHz に変換した音源上の開始・終了位置をサンプルフレームで指定できます。たとえば `{"sunny/14": [48000, 2880000]}` の形式のローカルJSONを `--loops` に渡します。

タイトル画面またはポーズ画面の **ACNL BGM** から、タイトルとディメンション別の再生を切り替えられます。音量は Minecraft の「音楽」で調節します。

原音、加工済み音源、生成パックはローカルで管理してください。

## ビルド

JDK 25 を使い、`gradlew.bat build`（Windows）または `sh ./gradlew build` を実行します。mod の JAR は `build/libs/` に出力されます。
