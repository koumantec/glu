/*
 * Copyright (c) 2013 Yan Pujante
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

package test.setup

import groovy.test.GroovyTestCase
import org.linkedin.glu.groovy.utils.shell.Shell
import org.linkedin.glu.groovy.utils.shell.ShellImpl
import org.pongasoft.glu.packaging.setup.KeysGenerator
import org.linkedin.util.codec.Checksums
import org.linkedin.util.codec.CodecUtils
import org.linkedin.util.codec.GluCodecs
import org.linkedin.util.codec.ObfuscatedPasswordCodec

import java.security.KeyStore
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import org.pongasoft.glu.provisioner.core.metamodel.KeysMetaModel

/**
 * @author yan@pongasoft.com  */
public class TestKeysGenerator extends GroovyTestCase
{
  public void testKeysGenerator()
  {
    ShellImpl.createTempShell { Shell shell ->

      def generator = new KeysGenerator(shell: shell,
                                        outputFolder: shell.toResource('/keys'),
                                        masterPassword: "abcdefgh",
                                        generateRelativeKeyStoreUri: true)

      KeysMetaModel keys = generator.generateKeys()

      def expectedPasswords = [
        agentKeyStore: '7bf1plAMU33BNrX69Wn4NEKT6ezTNyg7PBfv8JlkHZ7',
        agentKey: '7bf1plAMU33BNrX69Wn4NEKT6ezTNyg7PBfv8JlkHZ7', // PKCS12: same as the store
        agentTrustStore: '65ywI4VHj9SOU2WWDtg2kdc5DG405Hitp6QpvSoG_Uk',
        consoleKeyStore: 'biFlpoWBcQu3xGF3EDR0THwkN4mV2_0uBF1LHn6dOBn',
        consoleKey: 'biFlpoWBcQu3xGF3EDR0THwkN4mV2_0uBF1LHn6dOBn', // PKCS12: same as the store
        consoleTrustStore: 'dZu6nPYrMdLSmRntjFfQyf2ywoUGUpqs0JJPU4VaGGM'
      ]

      assertEquals(expectedPasswords, generator.passwords)

      // encrypted passwords: AES-256-GCM with a random iv => check that they decode properly
      def codec = GluCodecs.passwordCodec()
      assertEquals(expectedPasswords.keySet(), generator.encryptedPasswords.keySet())
      generator.encryptedPasswords.each { k, v ->
        assertTrue(v.startsWith(ObfuscatedPasswordCodec.PREFIX))
        assertEquals(expectedPasswords[k], CodecUtils.decodeString(codec, v))
      }

      assertEquals(new URI('agent.keystore'), keys.agentKeyStore.uri)
      assertTrue(shell.toResource("/keys/agent.keystore").exists())
      assertEquals(generator.encryptedPasswords.agentKeyStore, keys.agentKeyStore.storePassword)
      assertEquals(generator.encryptedPasswords.agentKey, keys.agentKeyStore.keyPassword)
      assertEquals(Checksums.compute(shell.toResource("/keys/agent.keystore").file.bytes), keys.agentKeyStore.checksum)

      assertEquals(new URI('agent.truststore'), keys.agentTrustStore.uri)
      assertTrue(shell.toResource("/keys/agent.truststore").exists())
      assertEquals(generator.encryptedPasswords.agentTrustStore, keys.agentTrustStore.storePassword)
      assertNull(keys.agentTrustStore.keyPassword)

      assertEquals(new URI('console.keystore'), keys.consoleKeyStore.uri)
      assertTrue(shell.toResource("/keys/console.keystore").exists())
      assertEquals(generator.encryptedPasswords.consoleKeyStore, keys.consoleKeyStore.storePassword)
      assertEquals(generator.encryptedPasswords.consoleKey, keys.consoleKeyStore.keyPassword)

      assertEquals(new URI('console.truststore'), keys.consoleTrustStore.uri)
      assertTrue(shell.toResource("/keys/console.truststore").exists())
      assertEquals(generator.encryptedPasswords.consoleTrustStore, keys.consoleTrustStore.storePassword)
      assertNull(keys.consoleTrustStore.keyPassword)

      // PKCS12, RSA 3072, SHA384withRSA
      def ks = KeyStore.getInstance(shell.toResource("/keys/console.keystore").file,
                                    expectedPasswords.consoleKeyStore.toCharArray())
      assertEquals('PKCS12', ks.type)
      X509Certificate cert = ks.getCertificate('console') as X509Certificate
      assertEquals('SHA384withRSA', cert.sigAlgName)
      assertEquals(3072, (cert.publicKey as RSAPublicKey).modulus.bitLength())
      assertNotNull(ks.getKey('console', expectedPasswords.consoleKey.toCharArray()))

      def consolePem = shell.toResource('/keys/console.pem')
      assertTrue(consolePem.exists())
      def consolePemContent = shell.cat(consolePem)

      // YP note: I have 2 versions of openssl installed... producing different outputs :(
      // /usr/bin/openssl used by IDEA (old)
      // /opt/local/bin/openssl (used by cli... most recent)
      assertTrue(consolePemContent.contains('-----BEGIN PRIVATE KEY-----'))
      assertTrue(consolePemContent.contains('-----END PRIVATE KEY-----'))
      assertTrue(consolePemContent.contains('-----BEGIN CERTIFICATE-----'))
      assertTrue(consolePemContent.contains('-----END CERTIFICATE-----'))
    }
  }

  public void testComputeChecksum()
  {
    ShellImpl.createTempShell { Shell shell ->

      def generator = new KeysGenerator(shell: shell,
                                        outputFolder: shell.toResource('/keys'),
                                        masterPassword: "abcdefgh")

      // since keystores and truststores change every time, we need to create a file for
      // which we control the content so that the checksum is predictable
      assertEquals('sha256:bef57ec7f53a6d40beb640a780a639c83bc29ac8a9816f1fc6c5c6dcd93c4721',
                   generator.computeChecksum(shell.saveContent('/foo.txt', 'abcdef')))
    }

  }
}