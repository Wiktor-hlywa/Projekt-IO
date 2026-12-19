package pl.tournaments.user;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import pl.tournaments.security.AuthenticatedUser;
import pl.tournaments.user.dto.ChangePasswordRequest;
import pl.tournaments.user.dto.ChangeRoleRequest;
import pl.tournaments.user.dto.RegisterRequest;
import pl.tournaments.user.dto.ResetPasswordRequest;
import pl.tournaments.user.dto.UpdateProfileRequest;
import pl.tournaments.user.dto.UserResponse;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService service;

    public UserController(UserService service){
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest req){
        return service.register(req);
    }

    @GetMapping
    public List<UserResponse> findAll(){
        return service.findAll();
    }

    @GetMapping("/{id}")
    public UserResponse getById(@PathVariable Long id){
        return service.getById(id);
    }
    @PatchMapping("/{id}/role")
    public UserResponse changeRole(@PathVariable Long id, @Valid @RequestBody ChangeRoleRequest req){
        return service.changeRole(id, req.role());
    }

    // reset hasla dowolnego uzytkownika (tylko admin - pilnuje tego SecurityConfig)
    @PutMapping("/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@PathVariable Long id, @Valid @RequestBody ResetPasswordRequest req){
        service.resetPassword(id, req.newPassword());
    }

    // usuniecie dowolnego uzytkownika (tylko admin - pilnuje tego SecurityConfig)
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteUser(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user){
        service.deleteUser(id, user.id());
    }

    @GetMapping("/me")
    public UserResponse getDataFromAuthenticated(@AuthenticationPrincipal AuthenticatedUser user){
        return service.getById(user.id());
    }

    @PatchMapping("/me")
    public UserResponse updateProfile(@Valid @RequestBody UpdateProfileRequest req,
                                      @AuthenticationPrincipal AuthenticatedUser user){
        return service.updateProfile(user.id(), req.firstName(), req.lastName());
    }

    @PutMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Valid @RequestBody ChangePasswordRequest req,
                               @AuthenticationPrincipal AuthenticatedUser user){
        service.changePassword(user.id(), req.currentPassword(), req.newPassword());
    }

    // usuwa konto i od razu wylogowuje
    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(@AuthenticationPrincipal AuthenticatedUser user, HttpServletRequest request){
        service.deleteAccount(user.id());
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
    }




}
