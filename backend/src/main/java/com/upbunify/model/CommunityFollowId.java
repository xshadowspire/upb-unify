package com.upbunify.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.UUID;

/** Cheia compusă din community_follows: o comunitate și un cont. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CommunityFollowId implements Serializable {
    private UUID community;
    private Long account;
}
