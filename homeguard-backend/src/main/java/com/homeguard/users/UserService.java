package com.homeguard.users;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.homeguard.common.error.ApiException;

@Service
@Transactional
public class UserService {

	private final UserRepository users;

	UserService(UserRepository users) {
		this.users = users;
	}

	@Transactional(readOnly = true)
	public UserResponse get(Long id) {
		return UserResponse.from(find(id));
	}

	public UserResponse update(Long id, String name, String timezone) {
		User user = find(id);
		user.updateProfile(name, timezone);
		return UserResponse.from(user);
	}

	private User find(Long id) {
		return users.findById(id).orElseThrow(() -> ApiException.notFound("User"));
	}

}
