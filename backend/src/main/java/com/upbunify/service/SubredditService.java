package com.upbunify.service;

import com.upbunify.dto.SubredditDto;
import com.upbunify.exception.ForbiddenException;
import com.upbunify.storage.StorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.upbunify.model.Account;
import com.upbunify.model.Subreddit;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.PostRepository;
import com.upbunify.repository.SubredditRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SubredditService {

    private final SubredditRepository subredditRepository;
    private final AccountRepository accountRepository;
    private final PostRepository postRepository;
    private final AuthenticationService authenticationService;
    private final StorageService storageService;
    private final FastContentFilterService contentFilterService;

    private static final Logger LOGGER = LoggerFactory.getLogger(SubredditService.class);

    public SubredditService(SubredditRepository subredditRepository,
                            AccountRepository accountRepository,
                            PostRepository postRepository,
                            AuthenticationService authenticationService,
                            StorageService storageService,
                            FastContentFilterService contentFilterService) {
        this.subredditRepository = subredditRepository;
        this.accountRepository = accountRepository;
        this.postRepository = postRepository;
        this.authenticationService = authenticationService;
        this.storageService = storageService;
        this.contentFilterService = contentFilterService;
    }

    public Subreddit createSubreddit(SubredditDto.CreateSubredditRequest request) {
        if (request == null) {
            LOGGER.warn("Create subreddit failed: request is null");
            throw new IllegalArgumentException("Request cannot be null");
        }

        String currentUsername = authenticationService.requireAuthenticatedUsername();
        requireStoredIcon(request.iconUrl());
        // Numele apare în link (/r/nume) și nu se mai poate schimba, deci îl refuzăm în loc să-l umplem cu steluțe.
        if (!request.name().equals(contentFilterService.sanitize(request.name()))) {
            throw new IllegalArgumentException("Community name contains a blocked word");
        }

        // „ACS” și „acs” ar arăta ca aceeași comunitate; indexul din V5 prinde și cererile simultane.
        if (subredditRepository.existsByNameIgnoreCase(request.name())) {
            LOGGER.warn("Create subreddit failed: subreddit already exists with name: {}", request.name());
            throw new IllegalArgumentException("Subreddit already exists");
        }

        Account creator = accountRepository.findByUsername(currentUsername)
                .orElseThrow(() -> {
                    LOGGER.warn("Create subreddit failed: creator not found with username: {}", currentUsername);
                    return new IllegalArgumentException("Creator not found");
                });

        Subreddit subreddit = new Subreddit();
        subreddit.setName(request.name());
        subreddit.setDisplayName(contentFilterService.sanitize(request.displayName()));
        subreddit.setDescription(contentFilterService.sanitize(request.description()));
        subreddit.setIconURL(request.iconUrl());
        subreddit.setCreator(creator);
        subreddit.setMemberCount(1);

        Subreddit savedSubreddit = subredditRepository.save(subreddit);
        LOGGER.info("Subreddit created successfully with name: {} by user: {}", savedSubreddit.getName(), currentUsername);
        return savedSubreddit;
    }

    public List<Subreddit> getAllSubreddits() {
        return subredditRepository.findAll();
    }

    public List<Subreddit> getSubredditsByCreatorUsername(String username) {
        return subredditRepository.findByCreator_Username(username);
    }

    public Subreddit getSubredditByName(String subredditName) {
        if (subredditName == null || subredditName.isBlank()) {
            throw new IllegalArgumentException("Subreddit name cannot be blank");
        }
        return subredditRepository.findByName(subredditName)
                .orElseThrow(() -> new IllegalArgumentException("Subreddit not found"));
    }

    public Subreddit editSubreddit(String name, SubredditDto.EditSubredditRequest request) {
        if (name == null) {
            LOGGER.warn("Edit subreddit failed: subreddit name is null");
            throw new IllegalArgumentException("Subreddit name cannot be null");
        }
        if (request == null) {
            LOGGER.warn("Edit subreddit failed: request is null");
            throw new IllegalArgumentException("Request cannot be null");
        }

        Subreddit subreddit = findOwnedByCurrentUser(name, "edit");

        // Only update fields that are provided in the request
        if (request.displayName() != null) {
            subreddit.setDisplayName(contentFilterService.sanitize(request.displayName()));
        }
        if (request.description() != null) {
            subreddit.setDescription(contentFilterService.sanitize(request.description()));
        }
        if (request.iconUrl() != null) {
            requireStoredIcon(request.iconUrl());
            subreddit.setIconURL(request.iconUrl());
        }

        subredditRepository.save(subreddit);
        LOGGER.info("Subreddit {} edited successfully", name);
        return subreddit;
    }

    @Transactional
    public void deleteSubreddit(String name) {
        if (name == null) {
            LOGGER.warn("Delete subreddit failed: subreddit name is null");
            throw new IllegalArgumentException("Subreddit name cannot be null");
        }

        Subreddit subreddit = findOwnedByCurrentUser(name, "delete");

        // Postările șterse rămân în tabel și trimit tot spre comunitate, deci și ele blochează ștergerea.
        if (postRepository.existsBySubreddit_Id(subreddit.getId())) {
            LOGGER.warn("Delete subreddit failed: subreddit {} has posts", name);
            throw new IllegalArgumentException(
                    "A community can only be deleted if it never had posts. Deleted posts count too.");
        }

        subredditRepository.deleteByName(name);
        LOGGER.info("Subreddit {} deleted successfully", name);
    }

    private Subreddit findOwnedByCurrentUser(String name, String action) {
        String currentUsername = authenticationService.requireAuthenticatedUsername();
        Account currentUser = accountRepository.findByUsername(currentUsername)
                .orElseThrow(() -> {
                    LOGGER.warn("{} subreddit failed: user not found with username: {}", action, currentUsername);
                    return new IllegalArgumentException("User not found");
                });

        Subreddit subreddit = subredditRepository.findByName(name)
                .orElseThrow(() -> {
                    LOGGER.warn("{} subreddit failed: subreddit not found with name: {}", action, name);
                    return new IllegalArgumentException("Subreddit not found");
                });

        if (subreddit.getCreator() == null || !subreddit.getCreator().getId().equals(currentUser.getId())) {
            LOGGER.warn("{} subreddit failed: user {} is not the creator of {}", action, currentUsername, name);
            throw new ForbiddenException("Only the subreddit creator can " + action + " it");
        }
        return subreddit;
    }

    // Iconița apare în bara laterală pentru orice vizitator; un link spre alt server ar afla IP-ul și ora fiecăruia.
    private void requireStoredIcon(String iconUrl) {
        if (iconUrl != null && !iconUrl.isBlank() && !storageService.isPublicUrl(iconUrl)) {
            throw new IllegalArgumentException("Icon must be an image uploaded to UPB Unify");
        }
    }
}
