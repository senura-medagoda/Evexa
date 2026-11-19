package com.evexa.mapper;

import com.evexa.dto.response.UserResponse;
import com.evexa.model.User;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface UserMapper {

    UserResponse toResponse(User user);
}