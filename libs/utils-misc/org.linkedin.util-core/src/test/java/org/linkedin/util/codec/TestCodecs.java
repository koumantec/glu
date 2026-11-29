/*
 * Copyright (c) 2026 the glu authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */

package org.linkedin.util.codec;

import junit.framework.TestCase;

import java.nio.charset.StandardCharsets;

/**
 * Tests for the codecs replacing the SHA-1 / scrambled base64 based ones.
 */
public class TestCodecs extends TestCase
{
  public void testHmacSHA256() throws Exception
  {
    // RFC 4231 test case 2
    HmacCodec codec = HmacCodec.createHmacSHA256Instance("Jefe", HexaCodec.INSTANCE);
    assertEquals("5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843",
                 CodecUtils.encodeString(codec, "what do ya want for nothing?"));

    String checksum = CodecUtils.encodeString(GluCodecs.remoteConfigCodec(), "abc");
    assertTrue(checksum.startsWith("hmac-sha256:"));
    assertEquals("hmac-sha256:".length() + 64, checksum.length());
  }

  public void testChecksums()
  {
    byte[] content = "abc\n".getBytes(StandardCharsets.UTF_8);
    String checksum = Checksums.compute(content);
    assertEquals("sha256:edeaaff3f1774ad2888673770c6d64097e391bc362d7d6fb34982ddf0efd18cb", checksum);
    assertFalse(Checksums.isLegacy(checksum));
    assertTrue(Checksums.verify(content, checksum, null));
    assertFalse(Checksums.verify("abd\n".getBytes(StandardCharsets.UTF_8), checksum, null));

    // legacy checksum (glu 5.x)
    String legacy = GluCodecs.legacyFileChecksumCodec().encode(content);
    assertTrue(Checksums.isLegacy(legacy));
    assertTrue(Checksums.verify(content, legacy, GluCodecs.legacyFileChecksumCodec()));
    assertFalse(Checksums.verify(content, legacy, null));
  }

  public void testObfuscatedPasswordCodec() throws Exception
  {
    ObfuscatedPasswordCodec codec = GluCodecs.passwordCodec();

    String encoded = CodecUtils.encodeString(codec, "linkedin");
    assertTrue(encoded.startsWith("{AES256-GCM}"));
    assertFalse(ObfuscatedPasswordCodec.isLegacy(encoded));
    assertEquals("linkedin", CodecUtils.decodeString(codec, encoded));

    // random iv => 2 different encodings
    assertFalse(encoded.equals(CodecUtils.encodeString(codec, "linkedin")));

    // value used in the dev configuration (dev-keys)
    assertEquals("linkedin",
                 CodecUtils.decodeString(codec, "{AES256-GCM}TbWHGDgubKfOHS-hu84n9ywX_0aVoHs1y0c9xXXtg2u791eD"));

    // legacy (glu 5.x) value of the dev configuration
    assertTrue(ObfuscatedPasswordCodec.isLegacy("nacEn92x8-1"));
    assertEquals("linkedin", CodecUtils.decodeString(codec, "nacEn92x8-1"));

    // altered value
    char[] chars = encoded.toCharArray();
    chars[chars.length - 1] = chars[chars.length - 1] == 'A' ? 'B' : 'A';
    try
    {
      CodecUtils.decodeString(codec, new String(chars));
      fail("altered value should be rejected");
    }
    catch(Codec.CannotDecodeException e)
    {
      // expected
    }

    // wrong passphrase
    try
    {
      CodecUtils.decodeString(new ObfuscatedPasswordCodec("other"), encoded);
      fail("wrong passphrase should be rejected");
    }
    catch(Codec.CannotDecodeException e)
    {
      // expected
    }

    // legacy values can be rejected
    try
    {
      CodecUtils.decodeString(new ObfuscatedPasswordCodec("gluos2way", null), "nacEn92x8-1");
      fail("legacy value should be rejected");
    }
    catch(Codec.CannotDecodeException e)
    {
      // expected
    }
  }
}
