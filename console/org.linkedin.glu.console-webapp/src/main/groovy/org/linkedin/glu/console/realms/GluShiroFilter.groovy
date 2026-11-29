/*
 * Copyright (c) 2026 Yan Pujante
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

package org.linkedin.glu.console.realms

import org.apache.shiro.web.mgt.WebSecurityManager
import org.apache.shiro.web.servlet.AbstractShiroFilter

/**
 * Binds the shiro <code>Subject</code> to every request (what the grails shiro plugin used to do).
 * There is no url based filter chain: authorization is handled by <code>AuthInterceptor</code>.
 *
 * @author yan@pongasoft.com
 */
class GluShiroFilter extends AbstractShiroFilter
{
  GluShiroFilter(WebSecurityManager securityManager)
  {
    setSecurityManager(securityManager)
  }
}
