package com.upbunify.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/** Cheia compusă din faculty_moderators: o facultate și un cont. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FacultyModeratorId implements Serializable {
    private Short faculty;
    private Long account;
}
