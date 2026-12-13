package com.codeday.rooms.auth;

import com.codeday.rooms.domain.User;
import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** Supplies {@link CurrentUser} controller parameters from the identification headers. */
@Component
public class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver {

	public static final String ID_HEADER = "X-User-Id";
	public static final String EMAIL_HEADER = "X-User-Email";

	private final AuthService auth;

	public CurrentUserArgumentResolver(AuthService auth) {
		this.auth = auth;
	}

	@Override
	public boolean supportsParameter(MethodParameter parameter) {
		return parameter.getParameterType() == CurrentUser.class;
	}

	@Override
	public CurrentUser resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
			NativeWebRequest request, WebDataBinderFactory binderFactory) {
		User user = auth.authenticate(request.getHeader(ID_HEADER), request.getHeader(EMAIL_HEADER));
		return new CurrentUser(user.idNumber(), user.role());
	}
}
