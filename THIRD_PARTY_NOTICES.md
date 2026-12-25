# Third-Party Notices

Eizo is licensed under the GNU General Public License v3.0 ([LICENSE](LICENSE)) and incorporates or communicates with the following open-source libraries and services.

---

## Vendored Modules (`third_party/`)

### MediaServiceCore
- Source: https://github.com/yuliskov/MediaServiceCore
- License: MIT License
- Copyright: `Copyright (c) 2020-present yuliskov`

```text
MIT License

Copyright (c) 2020-present yuliskov

Permission is hereby granted, free of charge, to any person obtaining
a copy of this software and associated documentation files (the
"Software"), to deal in the Software without restriction, including
without limitation the rights to use, copy, modify, merge, publish,
distribute, sublicense, and/or sell copies of the Software, and to
permit persons to whom the Software is furnished to do so, subject to
the following conditions:

The above copyright notice and this permission notice shall be
included in all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF
MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE
LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION
OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION
WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
```

### SharedModules
- Source: https://github.com/yuliskov/SharedModules
- License: MIT License
- Copyright: `Copyright (c) 2020-present yuliskov`

```text
MIT License

Copyright (c) 2020-present yuliskov

Permission is hereby granted, free of charge, to any person obtaining
a copy of this software and associated documentation files (the
"Software"), to deal in the Software without restriction, including
without limitation the rights to use, copy, modify, merge, publish,
distribute, sublicense, and/or sell copies of the Software, and to
permit persons to whom the Software is furnished to do so, subject to
the following conditions:

The above copyright notice and this permission notice shall be
included in all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF
MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE
LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION
OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION
WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
```

### J2V8
- Source: https://github.com/eclipsesource/J2V8 (vendored under `third_party/SharedModules/j2v8`)
- License: Eclipse Public License - v 1.0 (EPL-1.0)
- Full license text: `third_party/SharedModules/j2v8/LICENSE.txt`

See [docs/UPSTREAM_PATCHES.md](docs/UPSTREAM_PATCHES.md) for the build and OkHttp compatibility patches applied to the vendored modules.

---

## Libraries & Dependencies

| Component | License | Project / Source |
|---|---|---|
| AndroidX Media3 (ExoPlayer, DASH, HLS, UI, Session, OkHttp DataSource) | Apache-2.0 | https://github.com/androidx/media |
| Jetpack Compose & Compose for TV (`androidx.tv:tv-material`) | Apache-2.0 | https://developer.android.com/jetpack/compose |
| AndroidX Room (`androidx.room`) | Apache-2.0 | https://developer.android.com/jetpack/androidx/releases/room |
| OkHttp (`com.squareup.okhttp3:okhttp`) | Apache-2.0 | https://square.github.io/okhttp/ |
| Coil (`io.coil-kt:coil-compose`) | Apache-2.0 | https://coil-kt.github.io/coil/ |
| RxJava & RxAndroid (`io.reactivex.rxjava2`) | Apache-2.0 | https://github.com/ReactiveX/RxJava |

---

## External APIs

- **SponsorBlock API** (`https://sponsor.ajay.app`) - Crowd-sourced video segment skipping database (https://sponsor.ajay.app/). Segment submissions are licensed under CC BY-NC-SA 4.0 by SponsorBlock contributors.
- **Return YouTube Dislike API** (`https://returnyoutubedislikeapi.com`) - Open-source dislike and engagement estimation API (https://returnyoutubedislike.com/).
