package com.example.shows.screen;

import java.util.List;

/** A finished screen: what ScreenService builds and ScreenMapper turns into GraphQL. */
public record ScreenModel(String name, String title, List<ScreenComponent> components) {
}
