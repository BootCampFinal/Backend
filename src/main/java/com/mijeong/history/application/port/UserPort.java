package com.mijeong.history.application.port;

import java.util.Collection;
import java.util.Map;

public interface UserPort {

	Map<Long, String> getNicknames(Collection<Long> userIds);
}
