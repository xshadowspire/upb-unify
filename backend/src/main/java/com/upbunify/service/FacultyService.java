package com.upbunify.service;

import com.upbunify.dto.FacultyDto;
import com.upbunify.exception.EmailDomainNotAllowedException;
import com.upbunify.model.Faculty;
import com.upbunify.repository.FacultyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class FacultyService {

    private final FacultyRepository facultyRepository;

    public List<FacultyDto> list() {
        return facultyRepository.findAllWithDomains().stream().map(FacultyDto::withDomains).toList();
    }

    /** Facultatea se deduce din domeniul adresei: ana@stud.acs.upb.ro e la ACS. */
    public Faculty requireFacultyFor(String email) {
        String domain = email.substring(email.lastIndexOf('@') + 1).toLowerCase(Locale.ROOT);
        return facultyRepository.findByDomain(domain)
                .orElseThrow(() -> new EmailDomainNotAllowedException(
                        "Use your UPB student address, like name@stud.acs.upb.ro"));
    }
}
