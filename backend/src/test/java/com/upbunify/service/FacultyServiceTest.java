package com.upbunify.service;

import com.upbunify.exception.EmailDomainNotAllowedException;
import com.upbunify.model.Faculty;
import com.upbunify.repository.FacultyRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class FacultyServiceTest {
    @Mock
    private FacultyRepository facultyRepository;
    @InjectMocks
    private FacultyService facultyService;

    @Test
    public void findsTheFacultyFromTheEmailDomain() {
        Faculty acs = new Faculty((short) 3, "ACS", "acs", "Automatică și Calculatoare");
        when(facultyRepository.findByDomain("stud.acs.upb.ro")).thenReturn(Optional.of(acs));

        assertSame(acs, facultyService.requireFacultyFor("Ana.Pop@Stud.ACS.upb.ro"));
    }

    @Test
    public void rejectsAddressesOutsideUpb() {
        when(facultyRepository.findByDomain("gmail.com")).thenReturn(Optional.empty());

        assertThrows(EmailDomainNotAllowedException.class, () -> facultyService.requireFacultyFor("ana@gmail.com"));
    }
}
