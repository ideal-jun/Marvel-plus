package com.marvel.auth.service;

import com.marvel.auth.domain.vo.CaptchaVo;

public interface CaptchaService {

    CaptchaVo generate();

    void validate(String code, String uuid);
}
