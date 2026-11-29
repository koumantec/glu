/*
 * Copyright (c) 2011 Yan Pujante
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

package org.linkedin.glu.orchestration.engine.delta

import grails.gorm.annotation.Entity
import org.slf4j.Logger
import org.slf4j.LoggerFactory

/**
 * @author yan@pongasoft.com */
@Entity
class UserCustomDeltaDefinition
{
  public static final String MODULE = UserCustomDeltaDefinition.class.getName ();
  public static final Logger log = LoggerFactory.getLogger(MODULE);

  static constraints = {
    content(nullable: false, blank: false, validator: { val, obj ->
      try
      {
        def serializer = obj.customDeltaDefinitionSerializer
        def ppc1 = obj.prettyPrintedContent
        def ppc2 = serializer.deserialize(val, serializer.contentVersion)
        ppc2 = serializer.serialize(ppc2, true)
        return ppc1 == ppc2
      }
      catch (Exception e)
      {
        if(log.isDebugEnabled())
          log.debug("Exception while deserializing the object", e)
        return false
      }
    })
    // name of this entry must be unique for a given user only... (note that GORM 8 'unique'
    // constraint ignores a null username which is a valid "user" here, hence the custom validator)
    name(nullable: false, blank: false, validator: { val, obj ->
      if(val != obj.customDeltaDefinition?.name)
        return false
      return obj.isNameUniqueForUser() ? true : 'unique'
    })
    description(nullable: true, blank: true, validator: { val, obj ->
      return val == obj.customDeltaDefinition?.description
    })
    username(nullable: true, blank: false)
    fabric(nullable: true, blank: false)
    shareable(validator: { val, obj ->
      // does not make sense to have shareable set to false when the username is undefined!
      if(!val)
        return obj.username != null
      else
        return true
    })
  }

  static mapping = {
    columns {
      content type: 'text'
    }
  }

  /**
   * Automatically populated by gorm
   */
  Date dateCreated

  /**
   * Automatically populated by gorm
   */
  Date lastUpdated

  /**
   * Represent name from the definition (denormalized)
   */
  String name

  /**
   * Represent description from the definition (denormalized)
   */
  String description

  /**
   * Which user this object belongs to. YP note: not using a foreign key contraint on purpose: the
   * username may be <code>null</code> for 'any' user (custom deltas that belong to any user).
   */
  String username

  /**
   * The fabric to which the filter should only apply (<code>null</code> means any fabric)
   */
  String fabric

  /**
   * If a user creates a custom delta, by default other users can see it too
   */
  boolean shareable = true

  /**
   * content is a serialized version of the custom delta definition (computed lazily). Note that
   * the field must be named after the property (hibernate 5 / GORM 8 use field access)
   */
  private String content
  private CustomDeltaDefinition _customDeltaDefinition

  /**
   * The version to be able to properly deserialize if there is a need
   */
  int contentVersion

  /**
   * Will be injected automatically */
  CustomDeltaDefinitionSerializer customDeltaDefinitionSerializer

  String getContent()
  {
    if(content == null && customDeltaDefinitionSerializer)
    {
      content = customDeltaDefinitionSerializer.serialize(_customDeltaDefinition)
      contentVersion = customDeltaDefinitionSerializer.contentVersion
    }

    return content
  }

  /**
   * GORM event: makes sure the (lazy) content is computed before being validated / persisted
   */
  def beforeValidate()
  {
    getContent()
  }

  /**
   * @return <code>true</code> if there is no other entry with the same name for the same user
   * (<code>null</code> being a user)
   */
  boolean isNameUniqueForUser()
  {
    UserCustomDeltaDefinition.withSession { session ->
      // do not flush the session while validating (this object may be the one being flushed)
      // (hibernate is not a compile time dependency of this module: org.hibernate.FlushMode.MANUAL)
      def flushMode = session.hibernateFlushMode
      session.hibernateFlushMode = Enum.valueOf(flushMode.getClass(), 'MANUAL')
      try
      {
        def others = UserCustomDeltaDefinition.createCriteria().list {
          eq('name', name)
          if(username == null)
            isNull('username')
          else
            eq('username', username)
          if(id != null)
            ne('id', id)
          projections { id() }
        }
        return others.isEmpty()
      }
      finally
      {
        session.hibernateFlushMode = flushMode
      }
    }
  }

  String getPrettyPrintedContent()
  {
    return customDeltaDefinitionSerializer?.serialize(customDeltaDefinition, true)
  }

  void setContent(String content)
  {
    this.content = content
  }

  void updateContent(String content)
  {
    _customDeltaDefinition = customDeltaDefinitionSerializer?.deserialize(content, contentVersion)
    resetContent()
    name = _customDeltaDefinition.name
    description = _customDeltaDefinition.description
  }

  /**
   * hibernate (field access) reads the field directly (dirty checking) so the content is recomputed
   * right away when possible (it used to be computed lazily by the getter)
   */
  private void resetContent()
  {
    this.content = null
    getContent()
  }

  CustomDeltaDefinition getCustomDeltaDefinition()
  {
    if(_customDeltaDefinition == null)
    {
      try
      {
        _customDeltaDefinition = customDeltaDefinitionSerializer?.deserialize(content, contentVersion)
      }
      catch(Exception e)
      {
        // ok will be ignored and remain null
        if(log.isDebugEnabled())
          log.debug("Exception while deserializing the object", e)
      }
    }

    return _customDeltaDefinition
  }

  void setCustomDeltaDefinition(CustomDeltaDefinition customDeltaDefinition)
  {
    _customDeltaDefinition = customDeltaDefinition
    resetContent()
    name = customDeltaDefinition.name
    description = customDeltaDefinition.description
  }

  UserCustomDeltaDefinition clone()
  {
    new UserCustomDeltaDefinition(dateCreated: dateCreated,
                                  lastUpdated: lastUpdated,
                                  username: username,
                                  fabric: fabric,
                                  shareable: shareable,
                                  customDeltaDefinitionSerializer: customDeltaDefinitionSerializer,
                                  customDeltaDefinition: customDeltaDefinition.clone())
  }

  static transients = [
    'customDeltaDefinition',
    '_customDeltaDefinition',
    'customDeltaDefinitionSerializer',
    'prettyPrintedContent',
    'nameUniqueForUser'
  ]
}
