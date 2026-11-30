/*
 * Copyright (c) 2010-2010 LinkedIn, Inc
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

package org.linkedin.glu.console.domain

import org.linkedin.glu.console.security.Argon2PasswordHash
import org.linkedin.util.codec.Base64Codec
import org.linkedin.util.codec.CodecUtils
import org.linkedin.util.codec.OneWayCodec
import org.linkedin.util.codec.OneWayMessageDigestCodec
import org.mindrot.jbcrypt.BCrypt

import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Passwords are hashed with Argon2id (see {@link Argon2PasswordHash}).
 *
 * Hashes created by previous versions of glu are still accepted (and upgraded to Argon2id on the
 * next successful login, see {@link #needsRehash()}):
 * <ul>
 *   <li><code>salt</code> set: bcrypt (glu 4.x / 5.x)</li>
 *   <li>no <code>salt</code>: SHA-1 with a constant salt (glu &lt; 4.x)</li>
 * </ul>
 */
class DbUserCredentials
{
  static Argon2PasswordHash PASSWORD_HASH = Argon2PasswordHash.INSTANCE

  String username
  String oneWayHashPassword // password processed with one way hash (Argon2id PHC string)
  String x509Pem // Base64 encoded DER certificate
  String salt // only for legacy (bcrypt) hashes: Argon2id stores its salt in the PHC string

  boolean validatePassword(String password)
  {
    if(!password || !oneWayHashPassword)
      return false

    if(Argon2PasswordHash.isArgon2Hash(oneWayHashPassword))
      return PASSWORD_HASH.verify(password, oneWayHashPassword)

    if(salt)
    {
      // legacy: bcrypt
      try
      {
        return BCrypt.checkpw(salt + password, oneWayHashPassword)
      }
      catch(IllegalArgumentException ignored)
      {
        return false
      }
    }

    // legacy: non seeded SHA-1
    return MessageDigest.isEqual(computeLegacyOneWayHash(password).getBytes(StandardCharsets.UTF_8),
                                 oneWayHashPassword.getBytes(StandardCharsets.UTF_8))
  }

  /**
   * @return <code>true</code> if the hash is a legacy one (or uses weaker parameters) and should
   *         be recomputed (which can only be done when the clear password is known, ie on login)
   */
  boolean needsRehash()
  {
    oneWayHashPassword && PASSWORD_HASH.needsRehash(oneWayHashPassword)
  }

  void setPassword(String password)
  {
    // the setters must be called explicitly (and not the fields assigned directly) so that GORM
    // marks the properties dirty: otherwise the update of an existing entity is not saved
    setSalt(null)
    setOneWayHashPassword(PASSWORD_HASH.hash(password))
  }

  /**
   * @deprecated only to verify passwords stored by glu &lt; 4.x (SHA-1 with a constant salt)
   */
  @Deprecated
  public static String computeLegacyOneWayHash(String password)
  {
    OneWayCodec codec = OneWayMessageDigestCodec.createLegacySHA1Instance('glu', new Base64Codec())
    CodecUtils.encodeString(codec, password)
  }

  static constraints = {
    username(nullable: false, blank: false, unique: true)
    oneWayHashPassword(nullable: true, blank: false)
    x509Pem(nullable: true, blank: false)
    salt(nullable: true, blank: false)
  }

  static transients = ['password', 'PASSWORD_HASH']

}
