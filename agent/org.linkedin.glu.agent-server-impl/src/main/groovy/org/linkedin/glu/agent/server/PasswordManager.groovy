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

package org.linkedin.glu.agent.server

import groovy.cli.commons.CliBuilder
import org.linkedin.groovy.util.cli.CliUtils
import org.linkedin.util.codec.Checksums
import org.linkedin.util.codec.CodecUtils
import org.linkedin.util.codec.ObfuscatedPasswordCodec

/**
 * Password manager: encrypts a password (AES-256-GCM, see {@link ObfuscatedPasswordCodec}) or
 * computes the checksum (SHA-256) of a keystore / truststore for the agent configuration.
 *
 * @author ypujante@linkedin.com
 */
class PasswordManager
{
  public static void main(String[] args)
  {
    def cli = new CliBuilder(usage: './bin/password-manager.sh [-h] [-e] [-c <file>]')
    cli.h(longOpt: 'help', 'display help')
    cli.e(longOpt: 'encryptPassword', 'encrypt the password', args: 0, required: false)
    cli.c(longOpt: 'computeChecksum', 'compute checksum of a file (keystore/truststore)', args: 1, required: false)

    def options = CliUtils.parseCliOptions(cli: cli, args: args)

    if(!options || options.options.h)
    {
      cli.usage()
      return
    }

    if(options.c)
    {
      println Checksums.compute(new File(options.c).bytes)
      return
    }

    if(options.e)
    {
      def console = System.console()
      if(!console)
        throw new IllegalStateException("not in console mode...")

      char[] p0 = console.readPassword("%s:", "Enter the encryption passphrase (default to ${ObfuscatedPasswordCodec.DEFAULT_PASSPHRASE})")
      if(!p0)
        p0 = ObfuscatedPasswordCodec.DEFAULT_PASSPHRASE.toCharArray()

      def codec = new ObfuscatedPasswordCodec(new String(p0))

      char[] passwordToEncrypt = console.readPassword("%s:",
                                                      "Enter the password you want to encrypt")

      println CodecUtils.encodeString(codec, new String(passwordToEncrypt))
      return
    }

    println "Use -e or -c"
    cli.usage()
  }
}
