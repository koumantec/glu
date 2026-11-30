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

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Codec used to store passwords in configuration files (keystore passwords...).
 *
 * <p>Values are encrypted with AES-256-GCM (random 96 bits IV, 128 bits authentication tag), the
 * key being derived from a passphrase with PBKDF2-HMAC-SHA256. The encoded format is
 * <code>{AES256-GCM}&lt;base64url(iv || ciphertext || tag)&gt;</code>.</p>
 *
 * <p>Note that when the default (public) passphrase is used, this is obfuscation (it keeps the
 * passwords out of sight), not a protection against someone who can read the configuration.</p>
 *
 * <p>Values without the <code>{AES256-GCM}</code> prefix are legacy values (glu &lt;= 5.x,
 * scrambled base64 obtained with {@link Base64Codec}) and are still decoded (read only) so that
 * existing configurations keep working. {@link #encode(byte[])} always produces the new format.</p>
 *
 */
public class ObfuscatedPasswordCodec implements Codec
{
  public static final String PREFIX = "{AES256-GCM}";
  public static final String DEFAULT_PASSPHRASE = "gluos2way";

  private static final String CIPHER = "AES/GCM/NoPadding";
  private static final String KDF = "PBKDF2WithHmacSHA256";
  private static final int KDF_ITERATIONS = 600_000;
  private static final byte[] KDF_SALT =
    "org.linkedin.glu.ObfuscatedPasswordCodec.v1".getBytes(StandardCharsets.UTF_8);
  private static final int KEY_SIZE = 256;
  private static final int IV_SIZE = 12;
  private static final int TAG_SIZE = 128;

  private static final SecureRandom RANDOM = new SecureRandom();
  private static final Map<String, SecretKey> KEYS = new ConcurrentHashMap<>();
  private static final byte[] AAD = PREFIX.getBytes(StandardCharsets.UTF_8);

  public static final ObfuscatedPasswordCodec DEFAULT = new ObfuscatedPasswordCodec(DEFAULT_PASSPHRASE);

  private final SecretKey _key;
  private final Codec _legacyCodec;

  public ObfuscatedPasswordCodec(String passphrase)
  {
    this(passphrase, new Base64Codec(passphrase));
  }

  /**
   * @param legacyCodec codec used to decode legacy values (<code>null</code> to reject them)
   */
  public ObfuscatedPasswordCodec(String passphrase, Codec legacyCodec)
  {
    _key = KEYS.computeIfAbsent(passphrase, ObfuscatedPasswordCodec::deriveKey);
    _legacyCodec = legacyCodec;
  }

  public static boolean isLegacy(String value)
  {
    return value == null || !value.startsWith(PREFIX);
  }

  @Override
  public String encode(byte[] byteArray)
  {
    try
    {
      byte[] iv = new byte[IV_SIZE];
      RANDOM.nextBytes(iv);
      Cipher cipher = Cipher.getInstance(CIPHER);
      cipher.init(Cipher.ENCRYPT_MODE, _key, new GCMParameterSpec(TAG_SIZE, iv));
      cipher.updateAAD(AAD);
      byte[] encrypted = cipher.doFinal(byteArray);
      byte[] res = ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array();
      return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(res);
    }
    catch(GeneralSecurityException e)
    {
      throw new RuntimeException(e);
    }
  }

  @Override
  public byte[] decode(String s) throws CannotDecodeException
  {
    if(s == null)
      throw new CannotDecodeException("null value");

    if(isLegacy(s))
    {
      if(_legacyCodec == null)
        throw new CannotDecodeException("legacy (non " + PREFIX + ") values are not accepted");
      return _legacyCodec.decode(s);
    }

    try
    {
      byte[] bytes = Base64.getUrlDecoder().decode(s.substring(PREFIX.length()));
      if(bytes.length < IV_SIZE + TAG_SIZE / 8)
        throw new CannotDecodeException("value too short");
      Cipher cipher = Cipher.getInstance(CIPHER);
      cipher.init(Cipher.DECRYPT_MODE,
                  _key,
                  new GCMParameterSpec(TAG_SIZE, Arrays.copyOfRange(bytes, 0, IV_SIZE)));
      cipher.updateAAD(AAD);
      return cipher.doFinal(bytes, IV_SIZE, bytes.length - IV_SIZE);
    }
    catch(IllegalArgumentException | GeneralSecurityException e)
    {
      throw new CannotDecodeException("cannot decode value (wrong passphrase or altered value)", e);
    }
  }

  private static SecretKey deriveKey(String passphrase)
  {
    PBEKeySpec spec = new PBEKeySpec(passphrase.toCharArray(), KDF_SALT, KDF_ITERATIONS, KEY_SIZE);
    try
    {
      byte[] key = SecretKeyFactory.getInstance(KDF).generateSecret(spec).getEncoded();
      return new SecretKeySpec(key, "AES");
    }
    catch(GeneralSecurityException e)
    {
      throw new RuntimeException(e);
    }
    finally
    {
      spec.clearPassword();
    }
  }
}
