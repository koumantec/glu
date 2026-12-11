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
 * files (keystores, truststores...).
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
   * Verifies the checksum of the content (constant time comparison). Only
   * <code>sha256:&lt;hex&gt;</code> checksums are accepted.
   */
  public static boolean verify(byte[] content, String expectedChecksum)
  {
    if(expectedChecksum == null || !expectedChecksum.startsWith(PREFIX))
      return false;

    return MessageDigest.isEqual(compute(content).getBytes(StandardCharsets.UTF_8),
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
