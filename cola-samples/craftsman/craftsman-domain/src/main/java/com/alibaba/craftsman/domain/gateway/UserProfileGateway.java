package com.alibaba.craftsman.domain.gateway;

import com.alibaba.craftsman.domain.user.UserProfile;
import com.alibaba.craftsman.domain.valueobject.UserIdCursor;

import java.util.List;

/**
 * UserProfileGateway
 *
 * @author Frank Zhang
 * @date 2020-07-02 12:16 PM
 */
public interface UserProfileGateway {
    void create(UserProfile userProfile);
    void update(UserProfile userProfile);
    UserProfile getByUserId(String userId);
    List<UserIdCursor> listUserIdsAfterId(long lastId, int batchSize);
}
