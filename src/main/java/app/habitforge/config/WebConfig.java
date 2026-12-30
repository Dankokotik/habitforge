package app.habitforge.config;

import app.habitforge.user.AppUser;
import app.habitforge.user.StaleSessionException;
import app.habitforge.user.UserRepository;
import java.util.List;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Дає контролерам параметр {@link AppUser} зі свіжими даними поточного користувача. */
@Configuration
class WebConfig implements WebMvcConfigurer, HandlerMethodArgumentResolver {

    private final UserRepository users;

    WebConfig(UserRepository users) {
        this.users = users;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(this);
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType() == AppUser.class;
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mav, NativeWebRequest request,
                                  WebDataBinderFactory binders) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof AppUser session)) {
            throw new StaleSessionException();
        }
        // Після видалення акаунта чи зміни пароля старі сесії мають перестати діяти.
        return users.findById(session.id())
                .filter(fresh -> fresh.passwordHash().equals(session.passwordHash()))
                .orElseThrow(StaleSessionException::new);
    }
}
