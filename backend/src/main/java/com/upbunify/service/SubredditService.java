package com.upbunify.service;

import com.upbunify.dto.SubredditDto;
import com.upbunify.exception.ForbiddenException;
import com.upbunify.storage.StorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.upbunify.model.Account;
import com.upbunify.model.CommunityKind;
import com.upbunify.model.Subreddit;
import com.upbunify.repository.AccountRepository;
import com.upbunify.repository.CommunityFollowRepository;
import com.upbunify.repository.PostRepository;
import com.upbunify.repository.SubredditRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class SubredditService {

    private final SubredditRepository subredditRepository;
    private final AccountRepository accountRepository;
    private final PostRepository postRepository;
    private final AuthenticationService authenticationService;
    private final StorageService storageService;
    private final FastContentFilterService contentFilterService;
    private final PermissionService permissionService;
    private final CommunityFollowRepository communityFollowRepository;

    private static final Logger LOGGER = LoggerFactory.getLogger(SubredditService.class);

    public SubredditService(SubredditRepository subredditRepository,
                            AccountRepository accountRepository,
                            PostRepository postRepository,
                            AuthenticationService authenticationService,
                            StorageService storageService,
                            FastContentFilterService contentFilterService,
                            PermissionService permissionService,
                            CommunityFollowRepository communityFollowRepository) {
        this.communityFollowRepository = communityFollowRepository;
        this.subredditRepository = subredditRepository;
        this.accountRepository = accountRepository;
        this.postRepository = postRepository;
        this.authenticationService = authenticationService;
        this.storageService = storageService;
        this.contentFilterService = contentFilterService;
        this.permissionService = permissionService;
    }

    public Subreddit createSubreddit(SubredditDto.CreateSubredditRequest request) {
        String currentUsername = authenticationService.requireAuthenticatedUsername();
        requireStoredIcon(request.iconUrl());
        // Numele apare în link (/r/nume) și nu se mai poate schimba, deci îl refuzăm în loc să-l umplem cu steluțe.
        if (!request.name().equals(contentFilterService.sanitize(request.name()))) {
            throw new IllegalArgumentException("Community name contains a blocked word");
        }

        // „ACS” și „acs” ar arăta ca aceeași comunitate; indexul din V5 prinde și cererile simultane.
        if (subredditRepository.existsByNameIgnoreCase(request.name())) {
            LOGGER.warn("Create community failed: community already exists with name: {}", request.name());
            throw new IllegalArgumentException("Community already exists");
        }

        Account creator = accountRepository.findByUsername(currentUsername)
                .orElseThrow(() -> {
                    LOGGER.warn("Create subreddit failed: creator not found with username: {}", currentUsername);
                    return new IllegalArgumentException("Creator not found");
                });
        permissionService.requireActive(creator);

        Subreddit subreddit = new Subreddit();
        subreddit.setName(request.name());
        subreddit.setDisplayName(contentFilterService.sanitize(request.displayName()));
        subreddit.setDescription(contentFilterService.sanitize(request.description()));
        subreddit.setIconURL(request.iconUrl());
        subreddit.setCreator(creator);
        // Comunitatea e a facultății celui care o face și stă sub cea principală a ei;
        // a adminului (fără facultate) e deschisă tuturor și nu are părinte.
        subreddit.setFaculty(creator.getFaculty());
        if (creator.getFaculty() == null) {
            subreddit.setKind(CommunityKind.GENERAL);
        } else {
            subreddit.setKind(request.kind() == null ? CommunityKind.CLUB : CommunityKind.valueOf(request.kind()));
            subreddit.setParent(subredditRepository.findByFaculty_IdAndKind(creator.getFaculty().getId(), CommunityKind.FACULTY)
                    .orElseThrow(() -> new IllegalStateException("Faculty " + creator.getFaculty().getCode() + " has no main community")));
        }

        Subreddit savedSubreddit = subredditRepository.save(subreddit);
        LOGGER.info("Community created successfully with name: {} by user: {}", savedSubreddit.getName(), currentUsername);
        return savedSubreddit;
    }

    /** Oricine e logat poate urmări orice comunitate: urmărirea doar alege ce vede, nu dă drept de postare. */
    @Transactional
    public Subreddit setFollowing(String name, boolean following) {
        String currentUsername = authenticationService.requireAuthenticatedUsername();
        Account account = accountRepository.findByUsername(currentUsername)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        Subreddit community = getSubredditByName(name);
        if (following) {
            communityFollowRepository.follow(community.getId(), account.getId());
        } else {
            communityFollowRepository.unfollow(community.getId(), account.getId());
        }
        return community;
    }

    /** Completează urmăritorii și dacă îi urmărește cel logat: două interogări pentru toată lista, nu două pe comunitate. */
    @Transactional(readOnly = true)
    public List<SubredditDto.SubredditResponse> addFollows(List<SubredditDto.SubredditResponse> communities) {
        if (communities.isEmpty()) {
            return communities;
        }
        List<UUID> ids = communities.stream().map(SubredditDto.SubredditResponse::getId).toList();
        Map<UUID, Long> counts = new HashMap<>();
        for (Object[] row : communityFollowRepository.countByCommunityIds(ids)) {
            counts.put((UUID) row[0], (Long) row[1]);
        }
        String username = authenticationService.currentUsernameOrNull();
        Set<UUID> followed = username == null ? Set.of() : Set.copyOf(communityFollowRepository.findFollowedAmong(username, ids));
        for (SubredditDto.SubredditResponse community : communities) {
            community.setFollowerCount(counts.getOrDefault(community.getId(), 0L));
            community.setFollowing(followed.contains(community.getId()));
        }
        return communities;
    }

    public List<Subreddit> getAllSubreddits() {
        return subredditRepository.findAll();
    }

    public List<Subreddit> getSubredditsByCreatorUsername(String username) {
        return subredditRepository.findByCreator_Username(username);
    }

    public Subreddit getSubredditByName(String subredditName) {
        if (subredditName == null || subredditName.isBlank()) {
            throw new IllegalArgumentException("Community name cannot be blank");
        }
        return subredditRepository.findByName(subredditName)
                .orElseThrow(() -> new IllegalArgumentException("Community not found"));
    }

    public Subreddit editSubreddit(String name, SubredditDto.EditSubredditRequest request) {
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
        Subreddit subreddit = findOwnedByCurrentUser(name, "delete");

        // Comunitatea principală ține sub ea anii, materiile și cluburile facultății.
        if (subreddit.getKind() == CommunityKind.FACULTY) {
            throw new IllegalArgumentException("A faculty's main community cannot be deleted");
        }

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
                    LOGGER.warn("{} community failed: community not found with name: {}", action, name);
                    return new IllegalArgumentException("Community not found");
                });

        boolean creator = subreddit.getCreator() != null && subreddit.getCreator().getId().equals(currentUser.getId());
        // Ca la postări: un cont suspendat își mai poate șterge comunitatea lui; editarea și moderarea așteaptă.
        if (!(creator && "delete".equals(action))) {
            permissionService.requireActive(currentUser);
        }
        if (!creator && !permissionService.canModerate(currentUser, subreddit)) {
            LOGGER.warn("{} subreddit failed: user {} is neither the creator nor a moderator of {}", action, currentUsername, name);
            throw new ForbiddenException("Only the community creator or a moderator of its faculty can " + action + " it");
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
