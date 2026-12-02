# LabyCord — Privacy Policy

**Last updated: December 2, 2026**

## 1. Introduction

LabyCord is an independent Minecraft addon for Laby Client developed by AirLord56.

This Privacy Policy explains how LabyCord processes information when providing Discord voice integration.

## 2. Data processed

LabyCord may process the following information:

- Discord user IDs, usernames and display names.
- Discord avatars.
- Voice channel information and participant lists.
- Speaking, microphone and deafen states.
- Minecraft usernames.
- Locally configured Minecraft account mappings.
- OAuth2 access and refresh tokens.
- Addon configuration and preferences.

This information is used to provide the requested voice integration, account linking and configuration features.

## 3. Data storage and security

Authentication tokens, account mappings and preferences are processed locally on the user's device.

On Windows, OAuth2 access and refresh tokens are encrypted at rest using Windows Data Protection API (DPAPI).

When secure persistent storage is unavailable, authentication tokens are retained only in memory and are discarded when Minecraft closes.

LabyCord uses OAuth2 with PKCE and does not embed a Discord Client Secret or a fixed encryption key.

Users should not share addon configuration files or backups, particularly those created using earlier versions of LabyCord.

LabyCord does not operate a centralized backend or external database for user information.

## 4. Third-party services

LabyCord communicates with the following external services:

- Discord: authentication, voice integration and avatar retrieval.
- Skin Render (skinrender.dev): rendering Minecraft player heads.

Image requests may disclose the requested Minecraft username or Discord avatar identifier, the user's IP address and standard network metadata to the relevant service.

These services operate under their respective privacy policies.

## 5. Data not collected

LabyCord does not intentionally collect:

- Discord passwords.
- Private messages.
- Voice recordings.
- Payment information.

LabyCord does not sell personal data or use it for advertising or behavioral tracking.

## 6. Data retention and deletion

Local authentication tokens are retained until they are replaced or removed.

Users can delete locally stored authentication tokens using the disconnect option in the addon.

Users can also delete saved account mappings or remove the addon configuration files to erase locally stored preferences.

To fully revoke Discord authorization, users must remove LabyCord from Discord's Authorized Apps settings.

## 7. User rights

Subject to applicable law, users may request access, correction, deletion or restriction of their personal data, object to processing and exercise other applicable privacy rights.

Requests may be submitted using the contact information below.

Users may also lodge a complaint with their applicable data protection authority.

## 8. Contact

Data controller: @airlord56 on Discord

Developer: AirLord56

Privacy contact: @airlord56 on Discord

## 9. Changes to this policy

This Privacy Policy may be updated to reflect changes in LabyCord's functionality, data processing practices or legal requirements.

The latest version will be available in this repository.
