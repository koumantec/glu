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


import groovy.json.JsonOutput

/**
 * The "remote" tags (<code>g:remoteFunction</code>, <code>g:remoteLink</code>,
 * <code>g:submitToRemote</code>) were removed in grails 3. This is a (jQuery only)
 * reimplementation of the subset used by the console, generating the same javascript as the
 * grails 2 jQuery provider.
 *
 * @author yan@pongasoft.com
 */
class RemoteTagLib
{
  // same namespace as the original tags
  static namespace = 'g'

  /**
   * Returns the javascript (<code>jQuery.ajax(...)</code>) for an ajax call.
   *
   * Supported attributes: controller, action, id, url, params (Map or javascript String),
   * update (id or [success: id, failure: id]), method (default POST), before, after, onSuccess,
   * onFailure, onComplete, onLoading
   */
  def remoteFunction = { attrs ->
    out << buildRemoteFunction(attrs)
  }

  /**
   * Same as <code>g:link</code> but the link does an ajax call
   */
  def remoteLink = { attrs, body ->
    def a = new LinkedHashMap(attrs)
    def remoteAttrs = extractRemoteAttributes(a)
    def href = createLink(remoteAttrs.subMap(['controller', 'action', 'id', 'params', 'url']).findAll { k, v -> v != null })
    out << "<a href=\"${href}\" onclick=\"${buildRemoteFunction(remoteAttrs).encodeAsHTML()};return false;\""
    a.each { k, v -> out << " ${k}=\"${v.toString().encodeAsHTML()}\"" }
    out << ">"
    out << body()
    out << "</a>"
  }

  /**
   * A button which submits its (enclosing) form with an ajax call
   */
  def submitToRemote = { attrs ->
    def a = new LinkedHashMap(attrs)
    def remoteAttrs = extractRemoteAttributes(a)
    remoteAttrs.params = "jQuery(this).parents('form:first').serialize()"
    def value = a.remove('value') ?: 'Submit'
    def name = a.remove('name')
    out << "<input type=\"button\""
    if(name)
      out << " name=\"${name.toString().encodeAsHTML()}\""
    out << " value=\"${value.toString().encodeAsHTML()}\""
    out << " onclick=\"${buildRemoteFunction(remoteAttrs).encodeAsHTML()};return false\""
    a.each { k, v -> out << " ${k}=\"${v.toString().encodeAsHTML()}\"" }
    out << "/>"
  }

  private static final def REMOTE_ATTRIBUTES =
    ['controller', 'action', 'id', 'url', 'params', 'update', 'method', 'before', 'after',
     'onSuccess', 'onFailure', 'onComplete', 'onLoading', 'asynchronous', 'mapping']

  private Map extractRemoteAttributes(Map attrs)
  {
    def res = [:]
    REMOTE_ATTRIBUTES.each { k ->
      if(attrs.containsKey(k))
        res[k] = attrs.remove(k)
    }
    return res
  }

  private String buildRemoteFunction(Map attrs)
  {
    def linkAttrs = [:]
    ['controller', 'action', 'id', 'mapping'].each { if(attrs[it] != null) linkAttrs[it] = attrs[it] }
    def url = attrs.url instanceof Map ? createLink(attrs.url) : (attrs.url ?: createLink(linkAttrs))

    def method = (attrs.method ?: 'POST').toString().toUpperCase()

    StringBuilder sb = new StringBuilder()
    if(attrs.before)
      sb << attrs.before << ';'

    sb << "jQuery.ajax({type:'${method}'"

    def params = attrs.params
    if(params instanceof Map)
    {
      def data = params.findAll { k, v -> v != null }.collectEntries { k, v -> [k.toString(), v.toString()] }
      sb << ",data:${JsonOutput.toJson(data).replace('"', "'")}"
    }
    else if(params)
    {
      sb << ",data:${params}"
    }

    sb << ",url:'${url}'"

    if(attrs.onLoading)
      sb << ",beforeSend:function(jqXHR,settings){${attrs.onLoading};}"

    def update = attrs.update
    def successId = update instanceof Map ? update.success : update
    def failureId = update instanceof Map ? update.failure : null

    sb << ",success:function(data,textStatus){"
    if(successId)
      sb << "jQuery('#${successId}').html(data);"
    if(attrs.onSuccess)
      sb << "${attrs.onSuccess};"
    sb << "}"

    sb << ",error:function(XMLHttpRequest,textStatus,errorThrown){"
    if(failureId)
      sb << "jQuery('#${failureId}').html(XMLHttpRequest.responseText);"
    if(attrs.onFailure)
      sb << "${attrs.onFailure};"
    sb << "}"

    if(attrs.onComplete)
      sb << ",complete:function(XMLHttpRequest,textStatus){${attrs.onComplete}}"

    sb << "});"

    if(attrs.after)
      sb << attrs.after << ';'

    return sb.toString()
  }
}
