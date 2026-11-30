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

package org.linkedin.glu.grails.utils

import org.linkedin.util.codec.Base64Codec
import org.linkedin.util.codec.Codec

/**
 * Encoding of the (json) values stored in the console cookies: plain url safe base64 prefixed
 * with <code>b64.</code>. Cookies written by glu &lt;= 5.x (base64 with an alphabet shuffled from a
 * SHA-1 seed) are still decoded.
 */
class CookieCodec implements Codec
{
  public static final String PREFIX = 'b64.'

  private static final Codec LEGACY_CODEC = new Base64Codec('console')

  @Override
  String encode(byte[] byteArray)
  {
    PREFIX + Base64.urlEncoder.withoutPadding().encodeToString(byteArray)
  }

  @Override
  byte[] decode(String s) throws Codec.CannotDecodeException
  {
    if(s == null)
      throw new Codec.CannotDecodeException("null cookie")

    if(!s.startsWith(PREFIX))
      return LEGACY_CODEC.decode(s)

    try
    {
      Base64.urlDecoder.decode(s.substring(PREFIX.length()))
    }
    catch(IllegalArgumentException e)
    {
      throw new Codec.CannotDecodeException("invalid cookie", e)
    }
  }
}
