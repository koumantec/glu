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

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.NoSuchAlgorithmException;

/**
 * One way codec computing a keyed message authentication code (HMAC) of the input and encoding
 * the result with another codec. Replaces the "salted digest" constructions previously built with
 * {@link OneWayMessageDigestCodec} and SHA-1 (<code>H(key || message)</code> is not a MAC).
 *
 */
public class HmacCodec implements OneWayCodec
{
  public static final String HMAC_SHA256 = "HmacSHA256";
  public static final String HMAC_SHA512 = "HmacSHA512";

  private final String _algorithm;
  private final SecretKeySpec _key;
  private final OneWayCodec _codec;

  public HmacCodec(String algorithm, byte[] key, OneWayCodec codec)
    throws NoSuchAlgorithmException
  {
    _algorithm = algorithm;
    _key = new SecretKeySpec(key, algorithm);
    _codec = codec;
    Mac.getInstance(algorithm); // fail fast if the algorithm is not available
  }

  /**
   * @return an HMAC-SHA-256 codec using the (UTF-8 encoded) key
   */
  public static HmacCodec createHmacSHA256Instance(String key, OneWayCodec codec)
  {
    try
    {
      return new HmacCodec(HMAC_SHA256, key.getBytes(StandardCharsets.UTF_8), codec);
    }
    catch(NoSuchAlgorithmException e)
    {
      // HmacSHA256 is mandatory in every java platform
      throw new RuntimeException(e);
    }
  }

  @Override
  public String encode(byte[] byteArray)
  {
    try
    {
      Mac mac = Mac.getInstance(_algorithm);
      mac.init(_key);
      return _codec.encode(mac.doFinal(byteArray));
    }
    catch(GeneralSecurityException e)
    {
      // should not happen: verified in the constructor
      throw new RuntimeException(e);
    }
  }
}
