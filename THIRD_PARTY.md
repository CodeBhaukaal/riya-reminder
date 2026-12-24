# Third-party parts

The MIT licence in `LICENSE` covers only this project's own code, drawings and tunes. These parts keep their own terms:

| Part | Where | Terms |
|---|---|---|
| Hindi voice "priyamvada" (Piper) | `app/src/main/assets/tts/priya` | [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/): **no commercial use** |
| Hindi voice "rohan" (Piper) | `app/src/main/assets/tts/rohan` | Dataset: IIT Madras [IndicTTS](https://www.iitm.ac.in/donlab/indictts), see `MODEL_CARD` |
| English voice "vctk" (Piper) | `app/src/main/assets/tts/english` | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), [CSTR VCTK Corpus](https://datashare.ed.ac.uk/handle/10283/3443), University of Edinburgh |
| espeak-ng data, and espeak-ng inside sherpa-onnx | `app/src/main/assets/tts/espeak-ng-data`, `app/libs` | [GPL-3.0](https://github.com/espeak-ng/espeak-ng) |
| sherpa-onnx 1.13.8 | `app/libs/sherpa-onnx-1.13.8.aar` | [Apache-2.0](https://github.com/k2-fsa/sherpa-onnx) |
| Baloo 2 font | `app/src/main/res/font/baloo2.ttf` | [OFL-1.1](https://github.com/google/fonts/tree/main/ofl/baloo2) |

The int8 voice files come unmodified from the sherpa-onnx
[tts-models release](https://github.com/k2-fsa/sherpa-onnx/releases/tag/tts-models);
original voices: [rhasspy/piper-voices](https://huggingface.co/rhasspy/piper-voices).

A built APK contains all of these, so check the terms above before you sell it or put it on a store.
