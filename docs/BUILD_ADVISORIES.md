# Build and test advisory inventory — 2026-12-16

OSV batch queries covered all 477 Maven coordinates recorded while resolving the local debug/release/test/lint build (853 pinned artifacts/metadata files). There were matches for 19 coordinates and 54 distinct advisory IDs. **None belongs to the 75-coordinate release runtime graph.** This is a package/version database result, not a demonstration of exploitability. Missing vulnerability data does not prove safety.

Scopes below were checked against selected artifacts in `releaseRuntimeClasspath` (75), `debugUnitTestRuntimeClasspath` (116), `debugAndroidTestRuntimeClasspath` (9 incremental test artifacts) and the root/app build-plugin classpaths (143). "Other resolved tooling/metadata" means the coordinate was pinned during the broader build but is absent from those four selected artifact lists; it is not evidence that the package executes or ships. Test artifacts supplement the app's own runtime rather than replacing it.

## Matched coordinates

| Exact Maven coordinate | Selected scope | Advisory IDs |
| --- | --- | --- |
| `com.google.guava:guava:32.0.1-jre` | Build plugin classpath | [GHSA-xxph-c9ww-hj94](https://osv.dev/vulnerability/GHSA-xxph-c9ww-hj94) |
| `com.google.guava:guava:33.3.1-jre` | JVM tests | [GHSA-xxph-c9ww-hj94](https://osv.dev/vulnerability/GHSA-xxph-c9ww-hj94) |
| `com.google.protobuf:protobuf-java:3.22.3` | Other resolved tooling/metadata | [GHSA-735f-pc8j-v9w8](https://osv.dev/vulnerability/GHSA-735f-pc8j-v9w8) |
| `com.google.protobuf:protobuf-java:3.24.4` | Build plugin classpath | [GHSA-735f-pc8j-v9w8](https://osv.dev/vulnerability/GHSA-735f-pc8j-v9w8) |
| `com.google.protobuf:protobuf-kotlin:3.24.4` | Other resolved tooling/metadata | [GHSA-735f-pc8j-v9w8](https://osv.dev/vulnerability/GHSA-735f-pc8j-v9w8) |
| `io.netty:netty-codec:4.1.93.Final` | Build plugin classpath | [GHSA-3p8m-j85q-pgmj](https://osv.dev/vulnerability/GHSA-3p8m-j85q-pgmj), [GHSA-558v-64gr-wgg4](https://osv.dev/vulnerability/GHSA-558v-64gr-wgg4), [GHSA-mj4r-2hfc-f8p6](https://osv.dev/vulnerability/GHSA-mj4r-2hfc-f8p6) |
| `io.netty:netty-codec-http:4.1.93.Final` | Build plugin classpath | [GHSA-38f8-5428-x5cv](https://osv.dev/vulnerability/GHSA-38f8-5428-x5cv), [GHSA-4mp9-239f-g9hg](https://osv.dev/vulnerability/GHSA-4mp9-239f-g9hg), [GHSA-57rv-r2g8-2cj3](https://osv.dev/vulnerability/GHSA-57rv-r2g8-2cj3), [GHSA-5jpm-x58v-624v](https://osv.dev/vulnerability/GHSA-5jpm-x58v-624v), [GHSA-6cqp-g7gg-8hr5](https://osv.dev/vulnerability/GHSA-6cqp-g7gg-8hr5), [GHSA-6jqx-86gh-f27w](https://osv.dev/vulnerability/GHSA-6jqx-86gh-f27w), [GHSA-84h7-rjj3-6jx4](https://osv.dev/vulnerability/GHSA-84h7-rjj3-6jx4), [GHSA-8c42-7qj2-3j46](https://osv.dev/vulnerability/GHSA-8c42-7qj2-3j46), [GHSA-f6hv-jmp6-3vwv](https://osv.dev/vulnerability/GHSA-f6hv-jmp6-3vwv), [GHSA-fghv-69vj-qj49](https://osv.dev/vulnerability/GHSA-fghv-69vj-qj49), [GHSA-gcjf-9mgh-3p7g](https://osv.dev/vulnerability/GHSA-gcjf-9mgh-3p7g), [GHSA-hvcg-qmg6-jm4c](https://osv.dev/vulnerability/GHSA-hvcg-qmg6-jm4c), [GHSA-jppx-w49h-x2qq](https://osv.dev/vulnerability/GHSA-jppx-w49h-x2qq), [GHSA-m4cv-j2px-7723](https://osv.dev/vulnerability/GHSA-m4cv-j2px-7723), [GHSA-mvh2-crg5-v77c](https://osv.dev/vulnerability/GHSA-mvh2-crg5-v77c), [GHSA-pwqr-wmgm-9rr8](https://osv.dev/vulnerability/GHSA-pwqr-wmgm-9rr8), [GHSA-q4f6-jm68-57ww](https://osv.dev/vulnerability/GHSA-q4f6-jm68-57ww), [GHSA-v8h7-rr48-vmmv](https://osv.dev/vulnerability/GHSA-v8h7-rr48-vmmv), [GHSA-xxqh-mfjm-7mv9](https://osv.dev/vulnerability/GHSA-xxqh-mfjm-7mv9) |
| `io.netty:netty-codec-http2:4.1.93.Final` | Build plugin classpath | [GHSA-563q-j3cm-6jxm](https://osv.dev/vulnerability/GHSA-563q-j3cm-6jxm), [GHSA-5x3r-wrvg-rp6q](https://osv.dev/vulnerability/GHSA-5x3r-wrvg-rp6q), [GHSA-93wv-jw9v-4972](https://osv.dev/vulnerability/GHSA-93wv-jw9v-4972), [GHSA-c2gf-v879-257j](https://osv.dev/vulnerability/GHSA-c2gf-v879-257j), [GHSA-c69g-56f8-xwqj](https://osv.dev/vulnerability/GHSA-c69g-56f8-xwqj), [GHSA-f6hv-jmp6-3vwv](https://osv.dev/vulnerability/GHSA-f6hv-jmp6-3vwv), [GHSA-prj3-ccx8-p6x4](https://osv.dev/vulnerability/GHSA-prj3-ccx8-p6x4), [GHSA-w9fj-cfpg-grvv](https://osv.dev/vulnerability/GHSA-w9fj-cfpg-grvv), [GHSA-xpw8-rcwv-8f8p](https://osv.dev/vulnerability/GHSA-xpw8-rcwv-8f8p) |
| `io.netty:netty-common:4.1.93.Final` | Build plugin classpath | [GHSA-389x-839f-4rhx](https://osv.dev/vulnerability/GHSA-389x-839f-4rhx), [GHSA-xq3w-v528-46rv](https://osv.dev/vulnerability/GHSA-xq3w-v528-46rv) |
| `io.netty:netty-handler:4.1.93.Final` | Build plugin classpath | [GHSA-3qp7-7mw8-wx86](https://osv.dev/vulnerability/GHSA-3qp7-7mw8-wx86), [GHSA-4g8c-wm8x-jfhw](https://osv.dev/vulnerability/GHSA-4g8c-wm8x-jfhw), [GHSA-6mjq-h674-j845](https://osv.dev/vulnerability/GHSA-6mjq-h674-j845), [GHSA-c4c3-7fpv-j4q5](https://osv.dev/vulnerability/GHSA-c4c3-7fpv-j4q5), [GHSA-c653-97m9-rcg9](https://osv.dev/vulnerability/GHSA-c653-97m9-rcg9), [GHSA-fccg-mwvh-qqg4](https://osv.dev/vulnerability/GHSA-fccg-mwvh-qqg4), [GHSA-x4gw-5cx5-pgmh](https://osv.dev/vulnerability/GHSA-x4gw-5cx5-pgmh) |
| `io.netty:netty-handler-proxy:4.1.93.Final` | Build plugin classpath | [GHSA-45q3-82m4-75jr](https://osv.dev/vulnerability/GHSA-45q3-82m4-75jr) |
| `org.apache.commons:commons-compress:1.21` | Build plugin classpath | [GHSA-4265-ccf5-phj5](https://osv.dev/vulnerability/GHSA-4265-ccf5-phj5), [GHSA-4g9r-vxhx-9pgx](https://osv.dev/vulnerability/GHSA-4g9r-vxhx-9pgx) |
| `org.apache.httpcomponents:httpclient:4.5.6` | Other resolved tooling/metadata | [GHSA-7r82-7xv7-xcpj](https://osv.dev/vulnerability/GHSA-7r82-7xv7-xcpj) |
| `org.bitbucket.b_c:jose4j:0.9.5` | Build plugin classpath | [GHSA-3677-xxcr-wjqv](https://osv.dev/vulnerability/GHSA-3677-xxcr-wjqv) |
| `org.bouncycastle:bcpkix-jdk18on:1.79` | Build plugin classpath | [GHSA-wg6q-6289-32hp](https://osv.dev/vulnerability/GHSA-wg6q-6289-32hp) |
| `org.bouncycastle:bcprov-jdk18on:1.78.1` | JVM tests | [GHSA-574f-3g2m-x479](https://osv.dev/vulnerability/GHSA-574f-3g2m-x479), [GHSA-9pwp-9qqc-pr26](https://osv.dev/vulnerability/GHSA-9pwp-9qqc-pr26), [GHSA-c3fc-8qff-9hwx](https://osv.dev/vulnerability/GHSA-c3fc-8qff-9hwx), [GHSA-p93r-85wp-75v3](https://osv.dev/vulnerability/GHSA-p93r-85wp-75v3), [GHSA-qp49-qgx5-5m26](https://osv.dev/vulnerability/GHSA-qp49-qgx5-5m26) |
| `org.bouncycastle:bcprov-jdk18on:1.79` | Build plugin classpath | [GHSA-574f-3g2m-x479](https://osv.dev/vulnerability/GHSA-574f-3g2m-x479), [GHSA-9pwp-9qqc-pr26](https://osv.dev/vulnerability/GHSA-9pwp-9qqc-pr26), [GHSA-c3fc-8qff-9hwx](https://osv.dev/vulnerability/GHSA-c3fc-8qff-9hwx), [GHSA-p93r-85wp-75v3](https://osv.dev/vulnerability/GHSA-p93r-85wp-75v3), [GHSA-qp49-qgx5-5m26](https://osv.dev/vulnerability/GHSA-qp49-qgx5-5m26) |
| `org.jdom:jdom2:2.0.6` | Build plugin classpath | [GHSA-2363-cqg2-863c](https://osv.dev/vulnerability/GHSA-2363-cqg2-863c) |
| `org.jetbrains.kotlin:kotlin-gradle-plugin:2.1.20` | Build plugin classpath | [GHSA-r937-wjx7-w2jp](https://osv.dev/vulnerability/GHSA-r937-wjx7-w2jp) |

## Interpretation and follow-up

- Kotlin Gradle Plugin 2.1.20 matches [CVE-2026-53914 / GHSA-r937-wjx7-w2jp](https://github.com/advisories/GHSA-r937-wjx7-w2jp), unsafe deserialization of build-cache metadata (upstream Moderate). The published fixed line starts at 2.4.20-Beta1. This project has no remote build cache configured and Gradle task-output caching is not enabled by project configuration. Do not share writable caches with untrusted builds. This is risk reduction, **not a patched dependency**; a coordinated Kotlin/Compose/AGP upgrade remains required.
- AGP's tool graph includes Netty, Protobuf, JDOM, Commons Compress, jose4j and Bouncy Castle. Advisory preconditions include attacker-controlled protocol traffic, compressed/serialized/XML inputs and particular crypto operations. The app does not load these tools on the device. Their reachability inside every AGP/lint/device-tool code path has not been exhaustively audited. Treat untrusted projects/build inputs and shared caches as separate build-host attack surfaces.
- Robolectric's Guava/Bouncy Castle matches are test-only. No application `ObjectInputStream` use, custom cryptography, WebView or server using these packages was found. That observation does not negate upstream advisories or prove the build host safe.
- Upstream severities span Low through Critical; the catalog below preserves them. They must not be relabeled as critical remote vulnerabilities in this APK. Conversely, runtime-only license/OSV results must not hide these maintenance obligations.
- No transitive version was forced across the Android toolchain: unsupported overrides can break AGP or its protocol/serialization contracts. Dependency/toolchain upgrades with their own compatibility checks remain outstanding. Use trusted local sources/caches; do not build arbitrary third-party projects with credentials or signing keys available.
- Gradle SHA-256 verification prevents unnoticed artifact replacement after this reviewed baseline. It does not repair vulnerable library code, authenticate the bootstrap against publisher signing keys or validate caches downloaded outside Gradle (including Robolectric's Android runtimes). Runtime binary hashes were separately compared with fresh official HTTPS downloads; other pins were bootstrapped from resolved local artifacts.

## Upstream severity catalog

These are the API's `database_specific.severity` labels, not locally reassessed CVSS or exploitability scores. The API's short labels can differ from the detailed advisory's own impact discussion; follow the linked source for prerequisites and fixed versions.

| Advisory | Upstream severity | Summary |
| --- | --- | --- |
| [GHSA-2363-cqg2-863c](https://osv.dev/vulnerability/GHSA-2363-cqg2-863c) | HIGH | XML External Entity (XXE) Injection in JDOM |
| [GHSA-3677-xxcr-wjqv](https://osv.dev/vulnerability/GHSA-3677-xxcr-wjqv) | HIGH | jose4j is vulnerable to DoS via compressed JWE content |
| [GHSA-389x-839f-4rhx](https://osv.dev/vulnerability/GHSA-389x-839f-4rhx) | MODERATE | Denial of Service attack on windows app using Netty |
| [GHSA-38f8-5428-x5cv](https://osv.dev/vulnerability/GHSA-38f8-5428-x5cv) | MODERATE | Netty vulnerable to HTTP Request Smuggling due to malformed Transfer-Encoding |
| [GHSA-3p8m-j85q-pgmj](https://osv.dev/vulnerability/GHSA-3p8m-j85q-pgmj) | MODERATE | Netty's decoders vulnerable to DoS via zip bomb style attack |
| [GHSA-3qp7-7mw8-wx86](https://osv.dev/vulnerability/GHSA-3qp7-7mw8-wx86) | HIGH | Netty has an IPv6 Subnet Filter Bypass via Incorrect Comparator Masking |
| [GHSA-4265-ccf5-phj5](https://osv.dev/vulnerability/GHSA-4265-ccf5-phj5) | MODERATE | Apache Commons Compress: OutOfMemoryError unpacking broken Pack200 file |
| [GHSA-45q3-82m4-75jr](https://osv.dev/vulnerability/GHSA-45q3-82m4-75jr) | LOW | Netty has HTTP Header Injection via HttpProxyHandler Disabled Validation (Incomplete Fix CVE-2025-67735) |
| [GHSA-4g8c-wm8x-jfhw](https://osv.dev/vulnerability/GHSA-4g8c-wm8x-jfhw) | HIGH | SslHandler doesn't correctly validate packets which can lead to native crash when using native SSLEngine |
| [GHSA-4g9r-vxhx-9pgx](https://osv.dev/vulnerability/GHSA-4g9r-vxhx-9pgx) | MODERATE | Apache Commons Compress: Denial of service caused by an infinite loop for a corrupted DUMP file |
| [GHSA-4mp9-239f-g9hg](https://osv.dev/vulnerability/GHSA-4mp9-239f-g9hg) | MODERATE | Netty: WebSockets V07/V08 handshaker missing Connection/Upgrade validation |
| [GHSA-558v-64gr-wgg4](https://osv.dev/vulnerability/GHSA-558v-64gr-wgg4) | HIGH | Netty: [Bzip2Decoder] Infinite Loop in RLE State Machine Leads to Event-Loop Thread Hang |
| [GHSA-563q-j3cm-6jxm](https://osv.dev/vulnerability/GHSA-563q-j3cm-6jxm) | MODERATE | Netty susceptible to HTTP/2 Reset Attack with different on-the-wire signature |
| [GHSA-574f-3g2m-x479](https://osv.dev/vulnerability/GHSA-574f-3g2m-x479) | CRITICAL | Bouncy Castle for Java GOST 28147 CTR mode reuses keystream after 255 blocks |
| [GHSA-57rv-r2g8-2cj3](https://osv.dev/vulnerability/GHSA-57rv-r2g8-2cj3) | HIGH | Netty has HttpClientCodec response desynchronization |
| [GHSA-5jpm-x58v-624v](https://osv.dev/vulnerability/GHSA-5jpm-x58v-624v) | MODERATE | Netty's HttpPostRequestDecoder can OOM |
| [GHSA-5x3r-wrvg-rp6q](https://osv.dev/vulnerability/GHSA-5x3r-wrvg-rp6q) | MODERATE | Netty HTTP/2: Advertised MAX_CONCURRENT_STREAMS are not enforced |
| [GHSA-6cqp-g7gg-8hr5](https://osv.dev/vulnerability/GHSA-6cqp-g7gg-8hr5) | MODERATE | Netty: Security Control Bypass via CORS Short-Circuit Failure |
| [GHSA-6jqx-86gh-f27w](https://osv.dev/vulnerability/GHSA-6jqx-86gh-f27w) | HIGH | Netty SPDY SETTINGS frame count materializes unbounded settings map |
| [GHSA-6mjq-h674-j845](https://osv.dev/vulnerability/GHSA-6mjq-h674-j845) | MODERATE | netty-handler SniHandler 16MB allocation |
| [GHSA-735f-pc8j-v9w8](https://osv.dev/vulnerability/GHSA-735f-pc8j-v9w8) | HIGH | protobuf-java has potential Denial of Service issue |
| [GHSA-7r82-7xv7-xcpj](https://osv.dev/vulnerability/GHSA-7r82-7xv7-xcpj) | MODERATE | Cross-site scripting in Apache HttpClient |
| [GHSA-84h7-rjj3-6jx4](https://osv.dev/vulnerability/GHSA-84h7-rjj3-6jx4) | MODERATE | Netty has a CRLF Injection vulnerability in io.netty.handler.codec.http.HttpRequestEncoder |
| [GHSA-8c42-7qj2-3j46](https://osv.dev/vulnerability/GHSA-8c42-7qj2-3j46) | MODERATE | Netty Vulnerable to Cache Poisoning and Information Disclosure via CORS Vary Header Overwrite |
| [GHSA-93wv-jw9v-4972](https://osv.dev/vulnerability/GHSA-93wv-jw9v-4972) | HIGH | Netty: HTTP/2 decompression leaks ByteBuf reference count when the decompressor channel is already closed (Direct memory leak / OOM DoS) |
| [GHSA-9pwp-9qqc-pr26](https://osv.dev/vulnerability/GHSA-9pwp-9qqc-pr26) | CRITICAL | Bouncy Castle: Name Constraints bypass via trailing dot in rfc822Name and URI |
| [GHSA-c2gf-v879-257j](https://osv.dev/vulnerability/GHSA-c2gf-v879-257j) | MODERATE | netty-codec-http2: ByteBuf Reference-Count Leak in DelegatingDecompressorFrameListener Leads to Memory Exhaustion |
| [GHSA-c3fc-8qff-9hwx](https://osv.dev/vulnerability/GHSA-c3fc-8qff-9hwx) | MODERATE | Bouncy Castle has an LDAP injection |
| [GHSA-c4c3-7fpv-j4q5](https://osv.dev/vulnerability/GHSA-c4c3-7fpv-j4q5) | CRITICAL | Netty: SNI Routing Bypass via Fragmented TLS ClientHello Causing Fallback to Default SslContext |
| [GHSA-c653-97m9-rcg9](https://osv.dev/vulnerability/GHSA-c653-97m9-rcg9) | HIGH | Netty: Wrapping plain trust manager silently disables hostname verification |
| [GHSA-c69g-56f8-xwqj](https://osv.dev/vulnerability/GHSA-c69g-56f8-xwqj) | MODERATE | Netty: [codec-http2] Lack of Host Header Deduplication in HTTP/2→HTTP/1.x Translation Leads to Request Routing Bypass |
| [GHSA-f6hv-jmp6-3vwv](https://osv.dev/vulnerability/GHSA-f6hv-jmp6-3vwv) | HIGH | Netty: HttpContentDecompressor maxAllocation bypass when Content-Encoding set to br/zstd/snappy leads to decompression bomb DoS |
| [GHSA-fccg-mwvh-qqg4](https://osv.dev/vulnerability/GHSA-fccg-mwvh-qqg4) | MODERATE | Netty: Fragmented ClientHello records trigger quadratic pre-handshake reassembly in default SNI parsing |
| [GHSA-fghv-69vj-qj49](https://osv.dev/vulnerability/GHSA-fghv-69vj-qj49) | LOW | Netty vulnerable to request smuggling due to incorrect parsing of chunk extensions |
| [GHSA-gcjf-9mgh-3p7g](https://osv.dev/vulnerability/GHSA-gcjf-9mgh-3p7g) | MODERATE | Netty: CRLF Injection via Multipart Filename in Netty HttpPostRequestEncoder |
| [GHSA-hvcg-qmg6-jm4c](https://osv.dev/vulnerability/GHSA-hvcg-qmg6-jm4c) | MODERATE | Netty: HttpObjectDecoder skips arbitrary initial control characters when only initial CRLF characters are permitted |
| [GHSA-jppx-w49h-x2qq](https://osv.dev/vulnerability/GHSA-jppx-w49h-x2qq) | HIGH | Netty: [SpdyHttpDecoder] ByteBuf Reference Leak on RST_STREAM Leads to Native Memory Exhaustion |
| [GHSA-m4cv-j2px-7723](https://osv.dev/vulnerability/GHSA-m4cv-j2px-7723) | MODERATE | Netty vulnerable to HTTP Request Smuggling due to incorrect chunk size parsing |
| [GHSA-mj4r-2hfc-f8p6](https://osv.dev/vulnerability/GHSA-mj4r-2hfc-f8p6) | HIGH | Netty Lz4FrameDecoder is vulnerable to resource exhaustion |
| [GHSA-mvh2-crg5-v77c](https://osv.dev/vulnerability/GHSA-mvh2-crg5-v77c) | HIGH | Netty SPDY zlib header block continues decoded expansion after maxHeaderSize truncation |
| [GHSA-p93r-85wp-75v3](https://osv.dev/vulnerability/GHSA-p93r-85wp-75v3) | HIGH | Bouncy Castle Has Covert Timing Channel Vulnerability |
| [GHSA-prj3-ccx8-p6x4](https://osv.dev/vulnerability/GHSA-prj3-ccx8-p6x4) | HIGH | Netty affected by MadeYouReset HTTP/2 DDoS vulnerability |
| [GHSA-pwqr-wmgm-9rr8](https://osv.dev/vulnerability/GHSA-pwqr-wmgm-9rr8) | HIGH | Netty: HTTP Request Smuggling via Chunked Extension Quoted-String Parsing |
| [GHSA-q4f6-jm68-57ww](https://osv.dev/vulnerability/GHSA-q4f6-jm68-57ww) | MODERATE | Netty: [HttpContentEncoder] Unbounded Per-Connection Queue Growth via HTTP/1.1 Pipelining Leads to Denial of Service |
| [GHSA-qp49-qgx5-5m26](https://osv.dev/vulnerability/GHSA-qp49-qgx5-5m26) | HIGH | Bouncy Castle: Lazy ASN.1 sequence forcing resets nesting-depth guard |
| [GHSA-r937-wjx7-w2jp](https://osv.dev/vulnerability/GHSA-r937-wjx7-w2jp) | MODERATE | JetBrains Kotlin: Unsafe Deserialization in Kotlin Build Cache Enables Code Execution |
| [GHSA-v8h7-rr48-vmmv](https://osv.dev/vulnerability/GHSA-v8h7-rr48-vmmv) | MODERATE | Netty: Start-Line Injection in DefaultHttpRequest.setUri() Allows HTTP Request Smuggling and RTSP Request Injection |
| [GHSA-w9fj-cfpg-grvv](https://osv.dev/vulnerability/GHSA-w9fj-cfpg-grvv) | HIGH | Netty HTTP/2 CONTINUATION Frame Flood DoS via Zero-Byte Frame Bypass |
| [GHSA-wg6q-6289-32hp](https://osv.dev/vulnerability/GHSA-wg6q-6289-32hp) | MODERATE | Bouncy Castle Crypto Package For Java: Use of a Broken or Risky Cryptographic Algorithm vulnerability in bcpkix modules |
| [GHSA-x4gw-5cx5-pgmh](https://osv.dev/vulnerability/GHSA-x4gw-5cx5-pgmh) | HIGH | Netty: SNI handler pre-allocates up to 16 MiB from nine attacker bytes |
| [GHSA-xpw8-rcwv-8f8p](https://osv.dev/vulnerability/GHSA-xpw8-rcwv-8f8p) | HIGH | io.netty:netty-codec-http2 vulnerable to HTTP/2 Rapid Reset Attack |
| [GHSA-xq3w-v528-46rv](https://osv.dev/vulnerability/GHSA-xq3w-v528-46rv) | MODERATE | Denial of Service attack on windows app using netty |
| [GHSA-xxph-c9ww-hj94](https://osv.dev/vulnerability/GHSA-xxph-c9ww-hj94) | HIGH | Google Guava: CompactHashMap/CompactHashSet/MapMakerInternalMap deserialization triggers uncontrolled memory allocation |
| [GHSA-xxqh-mfjm-7mv9](https://osv.dev/vulnerability/GHSA-xxqh-mfjm-7mv9) | MODERATE | Netty HTTP/1.0 TE+CL Coexistence Bypasses Smuggling Sanitization |
