/*
 * Copyright (c) 2012-2013 Yan Pujante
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

package test.utils.io

import groovy.test.GroovyTestCase
import org.linkedin.glu.groovy.utils.io.GluGroovyIOUtils

/**
 * @author yan@pongasoft.com */
public class TestEncryptedStreams extends GroovyTestCase
{
  public void testEncryptAndDecryptWithSamePassword()
  {
    String text = "this is my test string"
    String password = "0o9ijht65tgfrdtg"

    byte[] encrypted = encrypt(password, text)

    assertFalse(new String(encrypted, "ISO-8859-1").contains(text))
    assertEquals(text, decrypt(password, encrypted))

    // encrypting twice gives a different result (random salt and iv)
    assertFalse(Arrays.equals(encrypted, encrypt(password, text)))

    // wrong password => authentication failure
    shouldFail(IOException) { decrypt("different", encrypted) }

    // altered content => authentication failure
    byte[] altered = encrypted.clone()
    altered[altered.length - 1] = (byte) (altered[altered.length - 1] ^ 1)
    shouldFail(IOException) { decrypt(password, altered) }

    // not an encrypted stream
    shouldFail(IOException) { decrypt(password, text.getBytes("UTF-8")) }
  }

  private static byte[] encrypt(String password, String text)
  {
    ByteArrayOutputStream baos = new ByteArrayOutputStream()
    GluGroovyIOUtils.withStreamToEncrypt(password, baos) { OutputStream os ->
      os << text
    }
    return baos.toByteArray()
  }

  private static String decrypt(String password, byte[] encrypted)
  {
    ByteArrayOutputStream baos = new ByteArrayOutputStream()
    GluGroovyIOUtils.withStreamToDecrypt(password, new ByteArrayInputStream(encrypted)) { InputStream is ->
      baos << is
    }
    return new String(baos.toByteArray(), "UTF-8")
  }
}
