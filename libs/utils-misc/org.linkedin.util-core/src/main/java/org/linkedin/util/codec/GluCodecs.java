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

/**
 * The codecs shared by the glu agent, the console and the setup tool.
 *
 * <ul>
 *   <li>passwords in configuration files: {@link ObfuscatedPasswordCodec} (AES-256-GCM)</li>
 *   <li>keystore / truststore checksums: {@link Checksums} (SHA-256)</li>
 *   <li>authentication of the remote configuration sent to an agent: HMAC-SHA256</li>
 * </ul>
 */
public final class GluCodecs
{
  public static final String PASSWORD_PASSPHRASE = ObfuscatedPasswordCodec.DEFAULT_PASSPHRASE;
  public static final String CHECKSUM_KEY = "gluos1way1";

  public static final String REMOTE_CONFIG_CHECKSUM_PREFIX = "hmac-sha256:";

  private GluCodecs()
  {
  }

  /**
   * @return the codec used to encrypt / decrypt the passwords stored in configuration files
   */
  public static ObfuscatedPasswordCodec passwordCodec()
  {
    return ObfuscatedPasswordCodec.DEFAULT;
  }

  /**
   * @return the codec used to compute the checksum of the remote configuration
   */
  public static OneWayCodec remoteConfigCodec()
  {
    final HmacCodec hmac = HmacCodec.createHmacSHA256Instance(CHECKSUM_KEY, HexaCodec.INSTANCE);
    return byteArray -> REMOTE_CONFIG_CHECKSUM_PREFIX + hmac.encode(byteArray);
  }
}
