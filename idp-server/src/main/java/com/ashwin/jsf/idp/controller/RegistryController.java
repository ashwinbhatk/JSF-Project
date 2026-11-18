package com.ashwin.jsf.idp.controller;

import com.ashwin.jsf.idp.service.ClientRegistry;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/developer/clients")
public class RegistryController {
    private final ClientRegistry registry;
    public RegistryController(ClientRegistry registry) { this.registry = registry; }

    @GetMapping
    List<ClientRegistry.View> list(Principal p, @RequestParam(defaultValue="0") int page) {
        return registry.list(p.getName(), page);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ClientRegistry.Created create(Principal p, @RequestBody ClientRegistry.Edit edit) {
        return registry.create(p.getName(), edit);
    }

    @PutMapping("/{id}")
    ClientRegistry.View update(Principal p, @PathVariable String id, @RequestBody ClientRegistry.Edit edit) {
        return registry.update(p.getName(), id, edit);
    }

    @PostMapping("/{id}/rotate-secret")
    ClientRegistry.Created rotate(Principal p, @PathVariable String id) { return registry.rotate(p.getName(), id); }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void disable(Principal p, @PathVariable String id) { registry.disable(p.getName(), id); }
}
