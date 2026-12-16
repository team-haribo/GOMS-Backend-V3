package com.teamharibo.goms.domain.outing.exception

import com.teamharibo.goms.global.exception.ErrorCode
import com.teamharibo.goms.global.exception.GlobalException

class ComingTimeNotAllowedException : GlobalException(ErrorCode.COMING_TIME_NOT_ALLOWED)
