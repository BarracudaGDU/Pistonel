# Componente ale altora

| Ce | Unde e | Licență |
| --- | --- | --- |
| Rețelele [PaddleOCR](https://github.com/PaddlePaddle/PaddleOCR) care citesc talonul: PP-OCRv4 (găsește textul) și PP-OCRv6 (îl citește), © Baidu și deținătorii drepturilor PaddleOCR, trecute în format ONNX de [gutenye/ocr](https://github.com/gutenye/ocr) și [RapidOCR](https://github.com/RapidAI/RapidOCR). Modificate aici: au rămas doar semnele de pe un talon, iar cifrele rețelelor sunt păstrate la jumătate de precizie (`android/modele.py`). | `android/assets/ocr/` | [Apache 2.0](Apache-2.0.txt) |
| [ONNX Runtime](https://github.com/microsoft/onnxruntime) 1.20.0, © Microsoft Corporation, care rulează rețelele pe telefon | în APK | [MIT](ONNX-Runtime-MIT.txt), cu [componentele ei](ONNX-Runtime-componente.txt) |
| Fontul [Geist](https://github.com/vercel/geist-font) | `android/assets/geist.ttf` | [SIL OFL 1.1](Geist-OFL-1.1.txt) |
| [Biblioteca standard Kotlin](https://github.com/JetBrains/kotlin), © JetBrains s.r.o. și contribuitorii Kotlin | în APK | [Apache 2.0](Apache-2.0.txt) |
