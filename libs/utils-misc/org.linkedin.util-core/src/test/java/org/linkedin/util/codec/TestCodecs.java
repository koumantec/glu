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
 * Tests for the glu codecs (HMAC-SHA256, SHA-256 checksums, AES-256-GCM passwords).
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
    assertTrue(Checksums.verify(content, checksum));
    assertFalse(Checksums.verify("abd\n".getBytes(StandardCharsets.UTF_8), checksum));

    // only sha256:<hex> checksums are accepted (no prefix, other format...)
    assertFalse(Checksums.verify(content, checksum.substring("sha256:".length())));
    assertFalse(Checksums.verify(content, "JSHZAn5IQfBVp1sy0PgA36fT_fD"));
    assertFalse(Checksums.verify(content, null));
  }

  public void testObfuscatedPasswordCodec() throws Exception
  {
    ObfuscatedPasswordCodec codec = GluCodecs.passwordCodec();

    String encoded = CodecUtils.encodeString(codec, "linkedin");
    assertTrue(encoded.startsWith("{AES256-GCM}"));
    assertEquals("linkedin", CodecUtils.decodeString(codec, encoded));

    // random iv => 2 different encodings
    assertFalse(encoded.equals(CodecUtils.encodeString(codec, "linkedin")));

    // value used in the dev configuration (dev-keys)
    assertEquals("linkedin",
                 CodecUtils.decodeString(codec, "{AES256-GCM}TbWHGDgubKfOHS-hu84n9ywX_0aVoHs1y0c9xXXtg2u791eD"));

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

    // values which are not {AES256-GCM} (ex: glu 5.x scrambled base64) are rejected
    try
    {
      CodecUtils.decodeString(codec, "nacEn92x8-1");
      fail("non encrypted value should be rejected");
    }
    catch(Codec.CannotDecodeException e)
    {
      // expected
    }
  }
}
