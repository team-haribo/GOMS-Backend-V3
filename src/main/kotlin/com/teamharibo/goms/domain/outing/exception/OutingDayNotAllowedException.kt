package com.teamharibo.goms.domain.outing.exception

import com.teamharibo.goms.global.exception.ErrorCode
import com.teamharibo.goms.global.exception.GlobalException

class OutingDayNotAllowedException : GlobalException(ErrorCode.OUTING_DAY_NOT_ALLOWED)
