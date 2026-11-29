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

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Self describing checksums (<code>sha256:&lt;hex&gt;</code>) used to verify the integrity of
 * files (keystores, truststores...). A checksum without the <code>sha256:</code> prefix is a
 * legacy checksum (glu &lt;= 5.x: salted SHA-1 encoded with a scrambled base64 codec) which can
 * only be verified by providing the legacy codec.
 *
 */
public final class Checksums
{
  public static final String ALGORITHM = "SHA-256";
  public static final String PREFIX = "sha256:";

  private Checksums()
  {
  }

  /**
   * @return <code>sha256:&lt;hex&gt;</code>
   */
  public static String compute(byte[] content)
  {
    return PREFIX + HexaCodec.INSTANCE.encode(digest(ALGORITHM, content));
  }

  /**
   * @return <code>true</code> if the checksum is not in the current format
   */
  public static boolean isLegacy(String checksum)
  {
    return checksum == null || !checksum.startsWith(PREFIX);
  }

  /**
   * Verifies the checksum of the content.
   *
   * @param legacyCodec the codec to use when the expected checksum is a legacy one
   *                    (<code>null</code> to reject legacy checksums)
   */
  public static boolean verify(byte[] content, String expectedChecksum, OneWayCodec legacyCodec)
  {
    if(expectedChecksum == null)
      return false;

    String computed;
    if(isLegacy(expectedChecksum))
    {
      if(legacyCodec == null)
        return false;
      computed = legacyCodec.encode(content);
    }
    else
      computed = compute(content);

    return MessageDigest.isEqual(computed.getBytes(StandardCharsets.UTF_8),
                                 expectedChecksum.getBytes(StandardCharsets.UTF_8));
  }

  /**
   * @return the digest of the content using the provided algorithm
   */
  public static byte[] digest(String algorithm, byte[] content)
  {
    try
    {
      return MessageDigest.getInstance(algorithm).digest(content);
    }
    catch(NoSuchAlgorithmException e)
    {
      throw new IllegalArgumentException("unsupported digest algorithm " + algorithm, e);
    }
  }
}
