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

package org.linkedin.glu.console.security

import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Password hashing with Argon2id (winner of the Password Hashing Competition, RFC 9106, first
 * choice of the OWASP password storage cheat sheet).
 *
 * <p>The hash is stored in the standard PHC string format:
 * <code>$argon2id$v=19$m=65536,t=3,p=4$&lt;salt&gt;$&lt;hash&gt;</code> (base64 without padding),
 * so that the parameters can be increased later without breaking existing hashes:
 * {@link #needsRehash(String)} tells when a hash should be recomputed (on the next login).</p>
 */
class Argon2PasswordHash
{
  public static final String PREFIX = '$argon2id$'

  // RFC 9106 "second recommended option" (64 MiB, 3 passes, 4 lanes)
  public static final int DEFAULT_MEMORY_KIB = 64 * 1024
  public static final int DEFAULT_ITERATIONS = 3
  public static final int DEFAULT_PARALLELISM = 4
  public static final int SALT_LENGTH = 16
  public static final int HASH_LENGTH = 32

  private static final SecureRandom SECURE_RANDOM = new SecureRandom()
  private static final Base64.Encoder B64_ENCODER = Base64.getEncoder().withoutPadding()
  private static final Base64.Decoder B64_DECODER = Base64.getDecoder()

  int memoryKiB = DEFAULT_MEMORY_KIB
  int iterations = DEFAULT_ITERATIONS
  int parallelism = DEFAULT_PARALLELISM

  public static final Argon2PasswordHash INSTANCE = new Argon2PasswordHash()

  static boolean isArgon2Hash(String hash)
  {
    hash?.startsWith(PREFIX)
  }

  /**
   * @return the PHC string of the password
   */
  String hash(String password)
  {
    byte[] salt = new byte[SALT_LENGTH]
    SECURE_RANDOM.nextBytes(salt)
    byte[] hash = compute(password, salt, memoryKiB, iterations, parallelism, HASH_LENGTH)
    "${PREFIX}v=19\$m=${memoryKiB},t=${iterations},p=${parallelism}\$${B64_ENCODER.encodeToString(salt)}\$${B64_ENCODER.encodeToString(hash)}".toString()
  }

  /**
   * @return <code>true</code> if the password matches the PHC string (constant time comparison)
   */
  boolean verify(String password, String phc)
  {
    def params = parse(phc)
    if(params == null || password == null)
      return false
    byte[] computed = compute(password, params.salt, params.m, params.t, params.p, params.hash.length)
    MessageDigest.isEqual(computed, params.hash)
  }

  /**
   * @return <code>true</code> if the hash has been computed with weaker parameters than the
   *         current ones
   */
  boolean needsRehash(String phc)
  {
    def params = parse(phc)
    params == null || params.m < memoryKiB || params.t < iterations || params.hash.length < HASH_LENGTH
  }

  private static Map parse(String phc)
  {
    if(!isArgon2Hash(phc))
      return null

    // $argon2id$v=19$m=65536,t=3,p=4$salt$hash
    def parts = phc.split('\\$')
    if(parts.length != 6 || parts[2] != 'v=19')
      return null

    try
    {
      def params = parts[3].split(',').collectEntries { String kv ->
        def (k, v) = kv.split('=') as List
        [k, Integer.parseInt(v)]
      }
      if(!(params.m && params.t && params.p))
        return null
      return [m: params.m, t: params.t, p: params.p,
              salt: B64_DECODER.decode(parts[4]), hash: B64_DECODER.decode(parts[5])]
    }
    catch(IllegalArgumentException ignored)
    {
      return null
    }
  }

  private static byte[] compute(String password, byte[] salt, int m, int t, int p, int length)
  {
    def parameters = new Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
      .withVersion(Argon2Parameters.ARGON2_VERSION_13)
      .withMemoryAsKB(m)
      .withIterations(t)
      .withParallelism(p)
      .withSalt(salt)
      .build()
    def generator = new Argon2BytesGenerator()
    generator.init(parameters)
    byte[] res = new byte[length]
    generator.generateBytes(password.getBytes(StandardCharsets.UTF_8), res)
    return res
  }
}
