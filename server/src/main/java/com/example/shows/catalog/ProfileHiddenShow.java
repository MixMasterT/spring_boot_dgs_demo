package com.example.shows.catalog;

/** One row of the profile_hidden_show join: which profile hides which show. */
public record ProfileHiddenShow(Long profileId, Show show) {
}
