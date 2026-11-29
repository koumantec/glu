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

package org.linkedin.glu.console

import grails.util.GrailsNameUtils

/**
 * Tags used by the console which do not exist anymore in grails 8.
 *
 * <code>g:actionSubmit</code> was removed in grails 4 (it relied on the <code>_action_xxx</code>
 * parameter which is not processed anymore). This reimplementation uses the html 5
 * <code>formaction</code> attribute (like <code>g:formActionSubmit</code>) and keeps the grails 2
 * semantic: the action defaults to the (property name of the) value, the controller and the id
 * to the ones of the current request.
 *
 * Supported attributes: value (required), action, controller, id, params + any html attribute
 */
class CompatTagLib
{
  static namespace = 'g'

  def actionSubmit = { attrs ->
    def a = new LinkedHashMap(attrs)
    def value = a.remove('value')
    if(value == null)
      throwTagError("Tag [actionSubmit] is missing required attribute [value]")

    def linkArgs = [
      controller: a.remove('controller') ?: controllerName,
      action: a.remove('action') ?: GrailsNameUtils.getPropertyName(value.toString().replace(' ', '')),
    ]
    def id = a.containsKey('id') ? a.remove('id') : params.id
    if(id != null)
      linkArgs.id = id
    def linkParams = a.remove('params')
    if(linkParams)
      linkArgs.params = linkParams

    out << "<input type=\"submit\" formaction=\"${createLink(linkArgs)}\""
    out << " value=\"${value.toString().encodeAsHTML()}\""
    a.each { k, v -> out << " ${k}=\"${v.toString().encodeAsHTML()}\"" }
    out << "/>"
  }

  /**
   * <code>g:renderException</code> (grails 2 error page): renders the message and the stack trace
   * of the exception
   */
  def renderException = { attrs ->
    Throwable exception = attrs.exception as Throwable
    if(!exception)
      return

    def sw = new StringWriter()
    exception.printStackTrace(new PrintWriter(sw))
    out << "<div class=\"message\"><strong>${(exception.message ?: exception.class.name).encodeAsHTML()}</strong></div>"
    out << "<pre class=\"stack\">${sw.toString().encodeAsHTML()}</pre>"
  }
}
