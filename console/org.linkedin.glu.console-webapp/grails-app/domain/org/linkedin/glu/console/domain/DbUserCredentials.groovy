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

/**
 * Passwords are hashed with Argon2id (see {@link Argon2PasswordHash}): no other format is accepted.
 */
class DbUserCredentials
{
  static Argon2PasswordHash PASSWORD_HASH = Argon2PasswordHash.INSTANCE

  String username
  String oneWayHashPassword // Argon2id PHC string (contains the salt and the parameters)
  String x509Pem // Base64 encoded DER certificate

  boolean validatePassword(String password)
  {
    if(!password || !oneWayHashPassword)
      return false

    return PASSWORD_HASH.verify(password, oneWayHashPassword)
  }

  void setPassword(String password)
  {
    // the setter must be called explicitly (and not the field assigned directly) so that GORM
    // marks the property dirty: otherwise the update of an existing entity is not saved
    setOneWayHashPassword(PASSWORD_HASH.hash(password))
  }

  static constraints = {
    username(nullable: false, blank: false, unique: true)
    oneWayHashPassword(nullable: true, blank: false)
    x509Pem(nullable: true, blank: false)
  }

  static transients = ['password', 'PASSWORD_HASH']

}
