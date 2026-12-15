(() => {
    "use strict";

    const MAX_MESSAGE_LENGTH = 500;
    const MAX_CHAT_IMAGE_BYTES = 5 * 1024 * 1024;
    const MAX_VOICE_BYTES = 10 * 1024 * 1024;
    const MAX_DOCUMENT_BYTES = 10 * 1024 * 1024;
    const MAX_PROFILE_IMAGE_BYTES = 3 * 1024 * 1024;
    const LANGUAGE_KEY = "connecthub-language";
    const THEME_KEY = "connecthub-theme";
    const MESSAGE_SOUND_KEY = "connecthub-message-sound";
    const typingUsers = new Map();
    const unreadCounts = new Map();
    const activeSubscriptions = new Set();
    const processedMessageIds = new Set();
    const onlineUserIds = new Set();

    const authScreen = document.getElementById("auth-screen");
    const chatApp = document.getElementById("chat-app");
    const authFeedback = document.getElementById("auth-feedback");
    const loginForm = document.getElementById("login-form");
    const registerForm = document.getElementById("register-form");
    const forgotPasswordForm = document.getElementById("forgot-password-form");
    const resetPasswordForm = document.getElementById("reset-password-form");
    const authTabs = document.querySelector(".auth-tabs");
    const conversationList = document.getElementById("conversation-list");
    const chatLayout = document.getElementById("chat-layout");
    const activeConversationPanel = document.getElementById("active-conversation");
    const emptyConversation = document.getElementById("empty-conversation");
    const messageList = document.getElementById("message-list");
    const messageEmptyState = document.getElementById("message-empty-state");
    const messageInput = document.getElementById("message-input");
    const messageForm = document.getElementById("message-form");
    const sendButton = document.getElementById("send-button");
    const imageInput = document.getElementById("image-input");
    const documentInput = document.getElementById("document-input");
    const attachImageButton = document.getElementById("attach-image-button");
    const shareDocumentButton = document.getElementById("share-document-button");
    const recordVoiceButton = document.getElementById("record-voice-button");
    const recordingIndicator = document.getElementById("recording-indicator");
    const recordingTimer = document.getElementById("recording-timer");
    const profilePictureInput = document.getElementById("profile-picture-input");
    const uploadProfilePictureButton = document.getElementById("upload-profile-picture");
    const changePasswordForm = document.getElementById("change-password-form");
    const editProfileForm = document.getElementById("edit-profile-form");
    const emojiToggle = document.getElementById("emoji-toggle");
    const emojiPicker = document.getElementById("emoji-picker");
    const characterCount = document.getElementById("character-count");
    const chatFeedback = document.getElementById("chat-feedback");
    const directDialog = document.getElementById("direct-dialog");
    const groupDialog = document.getElementById("group-dialog");
    const addMembersDialog = document.getElementById("add-members-dialog");
    const groupManagementDialog = document.getElementById("group-management-dialog");
    const forwardDialog = document.getElementById("forward-dialog");
    const profileDialog = document.getElementById("profile-dialog");
    const notificationSoundToggle = document.getElementById("notification-sound");
    const enableNotificationsButton = document.getElementById("enable-notifications");
    const notificationPermissionStatus = document.getElementById("notification-permission-status");
    const messageNotificationToast = document.getElementById("message-notification-toast");
    const emojiCharacters = [
        "😀", "😃", "😄", "😁", "😆", "😅", "😂", "🙂", "😉", "😊", "😍", "🥰",
        "😎", "🤔", "😴", "😢", "😭", "😡", "🙄", "🤗", "😇", "😋", "😜", "🤩", "🥳",
        "👋", "✋", "👌", "🤌", "✌️", "🤞", "🤟", "🤘", "🤙", "👍", "👎", "👏",
        "🙌", "🤲", "🙏", "💪", "❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍",
        "🤎", "💔", "💕", "💞", "💓", "💗", "💖", "💘", "💝", "🔥", "🎉", "✨",
        "💯", "✅", "❌", "⭐", "🌟", "🚀", "🎂", "☕", "🍕", "🌹", "🎈"
    ];

    const translations = {
        en: {
            authEyebrow: "YOUR SPACE TO CONNECT",
            welcomeTitle: "Good conversations start here.",
            welcomeCopy: "Join a group or start a private conversation.",
            signIn: "Sign in",
            createAccount: "Create account",
            email: "Email address",
            emailPlaceholder: "you@example.com",
            password: "Password",
            passwordPlaceholder: "Your password",
            firstName: "First name",
            lastName: "Last name",
            firstNamePlaceholder: "First name",
            lastNamePlaceholder: "Last name",
            confirmPassword: "Confirm password",
            confirmPasswordPlaceholder: "Enter your password again",
            passwordRule: "At least 12 characters",
            register: "Create account",
            verificationNote: "We’ll email you a verification link before your first sign in.",
            secureNote: "Your password is stored securely.",
            resendVerification: "Resend verification email",
            forgotPassword: "Forgot password?",
            forgotPasswordHelp: "Enter your account email and we’ll send a password reset link.",
            backToSignIn: "Back to sign in",
            sendResetLink: "Send reset link",
            newPassword: "New password",
            resetPasswordHelp: "Choose a new password for your account.",
            changePassword: "Change password",
            editProfile: "Edit profile",
            editProfileHelp: "Update the name shown in conversations.",
            saveProfile: "Save name",
            profileUpdated: "Profile name updated.",
            offline: "offline",
            showPassword: "Show password",
            hidePassword: "Hide password",
            online: "online",
            connecting: "Connecting…",
            reconnecting: "Reconnecting…",
            connectionOnline: "Online",
            workspace: "WORKSPACE",
            messages: "Messages",
            newDirect: "New direct message",
            newGroup: "New group",
            groups: "Groups",
            directMessages: "Direct",
            selectConversation: "Choose a conversation",
            selectConversationHint: "Select a group or start a private chat.",
            publicRoom: "The Lounge",
            publicGroup: "PUBLIC GROUP",
            groupChat: "GROUP CHAT",
            privateChat: "PRIVATE CHAT",
            noMessages: "No messages yet",
            sayHello: "Say hello and start the conversation.",
            newMessages: "New messages",
            writeMessage: "Write a message",
            messagePlaceholder: "Write a message…",
            sendHint: "Enter to send · Shift + Enter for a new line",
            chooseEmoji: "Choose emoji",
            insertEmoji: "Insert",
            send: "Send message",
            sendImage: "Send image",
            shareDocument: "Share document",
            documentMessage: "Document",
            documentTooLarge: "Documents must be 10 MB or smaller.",
            documentSent: "Document sent.",
            documentFile: "Open document",
            forward: "Forward",
            forwardTitle: "Forward message",
            forwardMessage: "Choose conversations",
            forwardSent: "Message forwarded.",
            selectForwardConversations: "Choose at least one conversation.",
            forwardLimit: "Forward to at most 10 conversations at once.",
            messageSent: "Sent",
            messageDelivered: "Delivered",
            messageReadBy: "Read by {read} of {total}",
            recordVoice: "Record voice note",
            stopRecording: "Stop recording",
            voiceNote: "Voice note",
            recording: "Recording",
            imageMessage: "Image",
            voiceMessage: "Voice note",
            imageTooLarge: "Images must be 5 MB or smaller.",
            voiceTooLarge: "Voice notes must be 10 MB or smaller.",
            imageSent: "Image sent.",
            voiceSent: "Voice note sent.",
            profileImageTooLarge: "Profile pictures must be 3 MB or smaller.",
            attachmentUnavailable: "This attachment is unavailable.",
            account: "ACCOUNT",
            accountDetails: "Account details",
            messageNotifications: "Message notifications",
            messageNotificationsHelp: "Get a popup and sound for messages in chats you're not viewing.",
            enableNotifications: "Enable browser notifications",
            notificationsEnabled: "Browser notifications enabled",
            notificationsBlocked: "Notifications blocked",
            notificationsUnsupported: "Notifications unavailable",
            notificationsPermissionPrompt: "Allow notifications to receive message popups outside this tab.",
            notificationsPermissionGranted: "Message popups will appear when new messages arrive.",
            notificationsPermissionDenied: "Allow notifications for this site in your browser settings.",
            notificationsSecureContext: "Browser notifications require HTTPS or localhost.",
            soundPlaybackBlocked: "Sound is blocked by the browser. Interact with the page to enable it.",
            messageSound: "Play a sound for new messages",
            newMessage: "New message",
            verifiedEmail: "Verified email",
            profilePicture: "Profile picture",
            profilePictureHelp: "Choose a JPEG or PNG image, up to 3 MB.",
            choosePhoto: "Choose photo",
            uploadPhoto: "Upload photo",
            noPhotoSelected: "No photo selected",
            photoUploaded: "Profile picture updated.",
            changePasswordHelp: "Confirm your current password and choose a new one.",
            currentPassword: "Current password",
            updatePassword: "Update password",
            passwordUpdated: "Your password was changed.",
            currentPasswordIncorrect: "Current password is incorrect.",
            passwordMustDiffer: "Choose a password different from your current password.",
            microphoneUnavailable: "Voice recording is not supported in this browser.",
            microphonePermission: "Allow microphone access to record a voice note.",
            recordingTooLarge: "This voice note is too large. Record a shorter note.",
            requestFailed: "The server rejected the request (HTTP {status}). Check the server log for details.",
            invalidMediaType: "Share a JPEG/PNG image, supported audio, or a PDF, Office, TXT, or CSV document.",
            uploadTooLarge: "The uploaded file is too large for this upload.",
            signOut: "Sign out",
            choosePerson: "Choose a person",
            createGroupTitle: "Create a group",
            groupName: "Group name",
            groupNamePlaceholder: "e.g. Weekend plans",
            addMembers: "Add members",
            createGroup: "Create group",
            loading: "Loading…",
            noConversations: "No conversations here yet.",
            noContacts: "No other verified accounts yet.",
            members: "{count} members",
            member: "{count} member",
            groupMembers: "Group members",
            groupMember: "Member",
            admin: "Admin",
            promoteAdmin: "Make admin",
            demoteAdmin: "Remove admin",
            removeMember: "Remove",
            leaveGroup: "Leave group",
            groupRoleChanged: "Group role updated.",
            groupMemberRemoved: "Member removed.",
            leftGroup: "You left the group.",
            memberRemoved: "You were removed from {group}.",
            groupAdmin: "Group admin",
            today: "Today",
            yesterday: "Yesterday",
            startChat: "Say hello to start this conversation.",
            typingOne: "{name} is typing…",
            typingTwo: "{first} and {second} are typing…",
            typingMany: "Several people are typing…",
            sendFailed: "Your message could not be sent. Please try again.",
            joined: "{name} joined the room",
            left: "{name} left the room",
            you: "You",
            authRequired: "Sign in to continue.",
            invalidLogin: "Email or password is incorrect.",
            verifyBeforeLogin: "Verify your email address before signing in.",
            registrationSuccess: "Account created. Check your email for the verification link.",
            verificationSuccess: "Email verified. You can now sign in.",
            resendSuccess: "If an unverified account exists, a verification email has been sent.",
            passwordResetRequested: "If a verified account exists, a password reset link has been sent to its email.",
            passwordResetSuccess: "Password changed. You can now sign in.",
            invalidResetLink: "Password reset link is invalid or expired. Request a new one.",
            emailSendFailure: "The email could not be sent. Check SMTP settings and try again.",
            passwordMismatch: "Passwords do not match.",
            passwordTooLong: "Password must not exceed 72 UTF-8 bytes.",
            requiredFields: "Please check the required fields and try again.",
            accountExists: "An account with that email already exists.",
            smtpMissing: "Email could not be sent. Configure SMTP and try resending the verification email.",
            invalidVerification: "Verification link is invalid or expired.",
            messageTooLong: "Messages must contain 1–500 characters.",
            groupNameInvalid: "Group name must be 1–80 characters.",
            groupLimit: "A group can have at most 50 members.",
            accountUnavailable: "One or more selected accounts are unavailable.",
            accountNotFound: "That account was not found.",
            notConversationMember: "You are not a member of this conversation.",
            conversationNotFound: "Conversation not found.",
            signInAgain: "Please sign in again.",
            genericError: "Something went wrong. Please try again.",
            accountCreatedHint: "Check your inbox, then sign in after verifying your email.",
            groupCreated: "Group created.",
            memberList: "Members",
            addGroupMembers: "Add group members",
            chooseMembers: "Choose people to add",
            selectMembers: "Select at least one person to add.",
            groupMembersAdded: "Members added to {group}.",
            addedToGroup: "You were added to {group} by {name}.",
            addedBy: "added by",
            unknownInviter: "unknown",
            groupOnlyMembers: "Members can only be added to private groups.",
            onlineRequired: "Connect to chat to use this feature.",
            backToConversations: "Back to conversations"
        },
        sw: {
            authEyebrow: "NAFASI YAKO YA KUUNGANA",
            welcomeTitle: "Mazungumzo mazuri yanaanzia hapa.",
            welcomeCopy: "Jiunge na kundi au anza mazungumzo ya faragha.",
            signIn: "Ingia",
            createAccount: "Fungua akaunti",
            email: "Barua pepe",
            emailPlaceholder: "wewe@example.com",
            password: "Nenosiri",
            passwordPlaceholder: "Nenosiri lako",
            firstName: "Jina la kwanza",
            lastName: "Jina la ukoo",
            firstNamePlaceholder: "Jina la kwanza",
            lastNamePlaceholder: "Jina la ukoo",
            confirmPassword: "Thibitisha nenosiri",
            confirmPasswordPlaceholder: "Andika nenosiri tena",
            passwordRule: "Angalau herufi 12",
            register: "Fungua akaunti",
            verificationNote: "Tutakutumia kiungo cha kuthibitisha barua pepe kabla ya kuingia.",
            secureNote: "Nenosiri lako linahifadhiwa kwa usalama.",
            resendVerification: "Tuma tena barua ya uthibitisho",
            forgotPassword: "Umesahau nenosiri?",
            forgotPasswordHelp: "Weka barua pepe ya akaunti yako tutakutumia kiungo cha kubadilisha nenosiri.",
            backToSignIn: "Rudi kwenye ukurasa wa kuingia",
            sendResetLink: "Tuma kiungo cha kubadilisha",
            newPassword: "Nenosiri jipya",
            resetPasswordHelp: "Chagua nenosiri jipya la akaunti yako.",
            changePassword: "Badilisha nenosiri",
            editProfile: "Hariri wasifu",
            editProfileHelp: "Badilisha jina linaloonekana kwenye mazungumzo.",
            saveProfile: "Hifadhi jina",
            profileUpdated: "Jina la wasifu limesasishwa.",
            offline: "nje ya mtandao",
            showPassword: "Onyesha nenosiri",
            hidePassword: "Ficha nenosiri",
            online: "mtandaoni",
            connecting: "Inaunganisha…",
            reconnecting: "Inaunganisha tena…",
            connectionOnline: "Uko mtandaoni",
            workspace: "MAZUNGUMZO",
            messages: "Ujumbe",
            newDirect: "Ujumbe wa faragha",
            newGroup: "Kundi jipya",
            groups: "Makundi",
            directMessages: "Faragha",
            selectConversation: "Chagua mazungumzo",
            selectConversationHint: "Chagua kundi au anza mazungumzo ya faragha.",
            publicRoom: "Sebule ya wote",
            publicGroup: "KUNDI LA WOTE",
            groupChat: "MAZUNGUMZO YA KUNDI",
            privateChat: "MAZUNGUMZO YA FARAGHA",
            noMessages: "Hakuna ujumbe bado",
            sayHello: "Salimia ili kuanzisha mazungumzo.",
            newMessages: "Ujumbe mpya",
            writeMessage: "Andika ujumbe",
            messagePlaceholder: "Andika ujumbe…",
            sendHint: "Enter kutuma · Shift + Enter kwa mstari mpya",
            chooseEmoji: "Chagua emoji",
            insertEmoji: "Weka",
            send: "Tuma ujumbe",
            sendImage: "Tuma picha",
            shareDocument: "Shiriki hati",
            documentMessage: "Hati",
            documentTooLarge: "Hati zisizidi MB 10.",
            documentSent: "Hati imetumwa.",
            documentFile: "Fungua hati",
            forward: "Sambaza",
            forwardTitle: "Sambaza ujumbe",
            forwardMessage: "Chagua mazungumzo",
            forwardSent: "Ujumbe umesambazwa.",
            selectForwardConversations: "Chagua angalau mazungumzo moja.",
            forwardLimit: "Sambaza kwa mazungumzo yasiyozidi 10 kwa wakati mmoja.",
            messageSent: "Umetumwa",
            messageDelivered: "Umefika",
            messageReadBy: "Imesomwa na {read} kati ya {total}",
            recordVoice: "Rekodi ujumbe wa sauti",
            stopRecording: "Simamisha kurekodi",
            voiceNote: "Ujumbe wa sauti",
            recording: "Inarekodi",
            imageMessage: "Picha",
            voiceMessage: "Ujumbe wa sauti",
            imageTooLarge: "Picha zisizidi MB 5.",
            voiceTooLarge: "Ujumbe wa sauti usizidi MB 10.",
            imageSent: "Picha imetumwa.",
            voiceSent: "Ujumbe wa sauti umetumwa.",
            profileImageTooLarge: "Picha za wasifu zisizidi MB 3.",
            attachmentUnavailable: "Faili hii haipatikani.",
            account: "AKAUNTI",
            accountDetails: "Taarifa za akaunti",
            messageNotifications: "Arifa za ujumbe",
            messageNotificationsHelp: "Pata kidirisha na sauti kwa ujumbe kwenye mazungumzo usiyoyatazama.",
            enableNotifications: "Washa arifa za kivinjari",
            notificationsEnabled: "Arifa za kivinjari zimewashwa",
            notificationsBlocked: "Arifa zimezuiwa",
            notificationsUnsupported: "Arifa hazipatikani",
            notificationsPermissionPrompt: "Ruhusu arifa ili upokee popup za ujumbe ukiwa nje ya ukurasa huu.",
            notificationsPermissionGranted: "Popup zitaonekana ujumbe mpya ukifika.",
            notificationsPermissionDenied: "Ruhusu arifa za tovuti hii kwenye mipangilio ya kivinjari.",
            notificationsSecureContext: "Arifa zinahitaji HTTPS au localhost.",
            soundPlaybackBlocked: "Kivinjari kimezuia sauti. Gusa ukurasa ili kuiwasha.",
            messageSound: "Piga sauti ujumbe mpya unapofika",
            newMessage: "Ujumbe mpya",
            verifiedEmail: "Barua pepe imethibitishwa",
            profilePicture: "Picha ya wasifu",
            profilePictureHelp: "Chagua picha ya JPEG au PNG, isiyozidi MB 3.",
            choosePhoto: "Chagua picha",
            uploadPhoto: "Pakia picha",
            noPhotoSelected: "Hakuna picha iliyochaguliwa",
            photoUploaded: "Picha ya wasifu imesasishwa.",
            changePasswordHelp: "Thibitisha nenosiri la sasa kisha weka jipya.",
            currentPassword: "Nenosiri la sasa",
            updatePassword: "Sasisha nenosiri",
            passwordUpdated: "Nenosiri lako limebadilishwa.",
            currentPasswordIncorrect: "Nenosiri la sasa si sahihi.",
            passwordMustDiffer: "Chagua nenosiri tofauti na la sasa.",
            microphoneUnavailable: "Kivinjari hiki hakiwezi kurekodi sauti.",
            microphonePermission: "Ruhusu matumizi ya maikrofoni ili kurekodi sauti.",
            recordingTooLarge: "Ujumbe huu wa sauti ni mkubwa sana. Rekodi mfupi zaidi.",
            requestFailed: "Seva imekataa ombi (HTTP {status}). Kagua logi ya seva kwa maelezo.",
            invalidMediaType: "Shiriki picha ya JPEG/PNG, sauti inayoungwa mkono, au hati ya PDF, Office, TXT au CSV.",
            uploadTooLarge: "Faili iliyopakiwa ni kubwa mno.",
            signOut: "Toka",
            choosePerson: "Chagua mtu",
            createGroupTitle: "Fungua kundi",
            groupName: "Jina la kundi",
            groupNamePlaceholder: "mf. Mipango ya wikendi",
            addMembers: "Ongeza wanachama",
            createGroup: "Fungua kundi",
            loading: "Inapakia…",
            noConversations: "Bado hakuna mazungumzo hapa.",
            noContacts: "Bado hakuna akaunti nyingine zilizothibitishwa.",
            members: "Wanachama {count}",
            member: "Mwanachama {count}",
            groupMembers: "Wanachama wa kundi",
            groupMember: "Mwanachama",
            admin: "Msimamizi",
            promoteAdmin: "Mfanye msimamizi",
            demoteAdmin: "Ondoa usimamizi",
            removeMember: "Ondoa",
            leaveGroup: "Ondoka kwenye kundi",
            groupRoleChanged: "Wajibu wa kundi umesasishwa.",
            groupMemberRemoved: "Mwanachama ameondolewa.",
            leftGroup: "Umeondoka kwenye kundi.",
            memberRemoved: "Umeondolewa kwenye kundi {group}.",
            groupAdmin: "Msimamizi wa kundi",
            today: "Leo",
            yesterday: "Jana",
            startChat: "Salimia ili kuanza mazungumzo haya.",
            typingOne: "{name} anaandika…",
            typingTwo: "{first} na {second} wanaandika…",
            typingMany: "Watu kadhaa wanaandika…",
            sendFailed: "Ujumbe haukutumwa. Tafadhali jaribu tena.",
            joined: "{name} amejiunga na chumba",
            left: "{name} ameondoka kwenye chumba",
            you: "Wewe",
            authRequired: "Ingia ili kuendelea.",
            invalidLogin: "Barua pepe au nenosiri si sahihi.",
            verifyBeforeLogin: "Thibitisha barua pepe yako kabla ya kuingia.",
            registrationSuccess: "Akaunti imefunguliwa. Angalia barua pepe kwa kiungo cha uthibitisho.",
            verificationSuccess: "Barua pepe imethibitishwa. Sasa unaweza kuingia.",
            resendSuccess: "Kama akaunti ambayo haijathibitishwa ipo, barua ya uthibitisho imetumwa.",
            passwordResetRequested: "Kama akaunti iliyothibitishwa ipo, kiungo cha kubadilisha nenosiri kimetumwa kwenye barua pepe yake.",
            passwordResetSuccess: "Nenosiri limebadilishwa. Sasa unaweza kuingia.",
            invalidResetLink: "Kiungo cha kubadilisha nenosiri si sahihi au muda wake umeisha. Omba kingine.",
            emailSendFailure: "Barua pepe haikutumwa. Kagua mipangilio ya SMTP kisha ujaribu tena.",
            passwordMismatch: "Manenosiri hayalingani.",
            passwordTooLong: "Nenosiri lisizidi baiti 72 za UTF-8.",
            requiredFields: "Tafadhali kagua sehemu zinazohitajika kisha ujaribu tena.",
            accountExists: "Akaunti yenye barua pepe hiyo tayari ipo.",
            smtpMissing: "Barua pepe haikutumwa. Weka mipangilio ya SMTP kisha tuma tena uthibitisho.",
            invalidVerification: "Kiungo cha uthibitisho si sahihi au muda wake umeisha.",
            messageTooLong: "Ujumbe uwe na herufi 1–500.",
            groupNameInvalid: "Jina la kundi liwe na herufi 1–80.",
            groupLimit: "Kundi linaweza kuwa na wanachama wasiozidi 50.",
            accountUnavailable: "Akaunti moja au zaidi zilizochaguliwa hazipatikani.",
            accountNotFound: "Akaunti hiyo haikupatikana.",
            notConversationMember: "Wewe si mwanachama wa mazungumzo haya.",
            conversationNotFound: "Mazungumzo hayakupatikana.",
            signInAgain: "Tafadhali ingia tena.",
            genericError: "Hitilafu imetokea. Tafadhali jaribu tena.",
            accountCreatedHint: "Angalia kikasha chako, kisha thibitisha barua pepe kabla ya kuingia.",
            groupCreated: "Kundi limefunguliwa.",
            memberList: "Wanachama",
            addGroupMembers: "Ongeza wanachama wa kundi",
            chooseMembers: "Chagua watu wa kuongeza",
            selectMembers: "Chagua angalau mtu mmoja wa kuongeza.",
            groupMembersAdded: "Wanachama wameongezwa kwenye {group}.",
            addedToGroup: "Umeongezwa kwenye {group} na {name}.",
            addedBy: "ameongezwa na",
            unknownInviter: "haijulikani",
            groupOnlyMembers: "Wanachama wanaweza kuongezwa kwenye makundi binafsi pekee.",
            onlineRequired: "Unganisha kwenye chat ili kutumia kipengele hiki.",
            backToConversations: "Rudi kwenye mazungumzo"
        }
    };

    let language = localStorage.getItem(LANGUAGE_KEY) === "sw" ? "sw" : "en";
    let currentUser = null;
    let passwordResetToken = null;
    let conversations = [];
    let contacts = [];
    let activeConversation = null;
    let currentFilter = "GROUPS";
    let stompClient = null;
    let connected = false;
    let typingSent = false;
    let pendingMessage = null;
    let pendingMessageConversationId = null;
    let typingTimeout = null;
    let unseenMessages = 0;
    let lastSender = null;
    let lastMessageType = null;
    let lastRenderedDateKey = null;
    let messageToForward = null;
    let mediaRecorder = null;
    let recordingStream = null;
    let recordingChunks = [];
    let recordingTimerInterval = null;
    let recordingStartedAt = 0;
    let recordingConversationId = null;
    let discardRecording = false;
    let requestingMicrophone = false;
    let uploadingMedia = false;
    let profilePicturePreviewUrl = null;
    let messageSoundEnabled = localStorage.getItem(MESSAGE_SOUND_KEY) !== "false";
    let messageAudioContext = null;
    let messageToastTimer = null;

    initializeTheme();
    applyLanguage(language);
    bindInterface();
    bootstrap();

    function t(key, values = {}) {
        let text = translations[language][key] || translations.en[key] || key;
        Object.entries(values).forEach(([name, value]) => {
            text = text.replace(`{${name}}`, String(value));
        });
        return text;
    }

    function applyLanguage(nextLanguage) {
        language = nextLanguage === "sw" ? "sw" : "en";
        localStorage.setItem(LANGUAGE_KEY, language);
        document.documentElement.lang = language;

        document.querySelectorAll("[data-i18n]").forEach((element) => {
            element.textContent = t(element.dataset.i18n);
        });
        document.querySelectorAll("[data-i18n-placeholder]").forEach((element) => {
            element.placeholder = t(element.dataset.i18nPlaceholder);
        });
        document.querySelectorAll("[data-i18n-title]").forEach((element) => {
            element.title = t(element.dataset.i18nTitle);
        });
        emojiToggle.setAttribute("aria-label", t("chooseEmoji"));
        renderEmojiPicker();
        document.querySelectorAll(".language-toggle").forEach((button) => {
            button.textContent = language === "en" ? "SW" : "EN";
            button.setAttribute("aria-label", language === "en" ? "Badili lugha" : "Change language");
        });
        document.querySelectorAll("[data-password-toggle]").forEach(updatePasswordToggle);
        updateVoiceButtonLabel();
        updateNotificationPermissionStatus();

        if (activeConversation) {
            updateConversationHeader(activeConversation);
            renderMessages(activeConversationMessages);
        }
        renderConversations();
        renderTyping();
        updateConnectionStatus(connected);
    }

    function updatePasswordToggle(button) {
        const passwordInput = document.getElementById(button.dataset.passwordTarget);
        const visible = passwordInput.type === "text";
        const label = visible ? t("hidePassword") : t("showPassword");
        button.setAttribute("aria-label", label);
        button.title = label;
        button.querySelector("i").className = visible ? "bi bi-eye-slash" : "bi bi-eye";
    }

    function updateNotificationPermissionStatus() {
        if (!("Notification" in window)) {
            enableNotificationsButton.disabled = true;
            enableNotificationsButton.textContent = t("notificationsUnsupported");
            notificationPermissionStatus.textContent = t("notificationsUnsupported");
            return;
        }
        if (!window.isSecureContext) {
            enableNotificationsButton.disabled = true;
            enableNotificationsButton.textContent = t("notificationsUnsupported");
            notificationPermissionStatus.textContent = t("notificationsSecureContext");
            return;
        }

        const permission = window.Notification.permission;
        enableNotificationsButton.disabled = permission !== "default";
        enableNotificationsButton.textContent = permission === "granted"
            ? t("notificationsEnabled")
            : permission === "denied" ? t("notificationsBlocked") : t("enableNotifications");
        notificationPermissionStatus.textContent = permission === "granted"
            ? t("notificationsPermissionGranted")
            : permission === "denied"
                ? t("notificationsPermissionDenied")
                : t("notificationsPermissionPrompt");
    }

    async function requestBrowserNotifications() {
        if (!("Notification" in window) || !window.isSecureContext) {
            updateNotificationPermissionStatus();
            return;
        }
        enableNotificationsButton.disabled = true;
        try {
            await window.Notification.requestPermission();
        } catch (error) {
            updateNotificationPermissionStatus();
            notificationPermissionStatus.textContent = t("genericError");
            return;
        }
        updateNotificationPermissionStatus();
    }

    function initializeMessageAudio() {
        if (!messageSoundEnabled) {
            return;
        }
        if (!messageAudioContext) {
            const AudioContextConstructor = window.AudioContext || window.webkitAudioContext;
            if (!AudioContextConstructor) {
                return;
            }
            messageAudioContext = new AudioContextConstructor();
        }
        if (messageAudioContext.state === "suspended") {
            messageAudioContext.resume().catch(() => {
                notificationPermissionStatus.textContent = t("soundPlaybackBlocked");
            });
        }
    }

    function playMessageSound() {
        initializeMessageAudio();
        if (!messageSoundEnabled || !messageAudioContext || messageAudioContext.state !== "running") {
            return;
        }

        const startAt = messageAudioContext.currentTime;
        const oscillator = messageAudioContext.createOscillator();
        const volume = messageAudioContext.createGain();
        oscillator.type = "sine";
        oscillator.frequency.setValueAtTime(740, startAt);
        volume.gain.setValueAtTime(0.0001, startAt);
        volume.gain.exponentialRampToValueAtTime(0.06, startAt + 0.02);
        volume.gain.exponentialRampToValueAtTime(0.0001, startAt + 0.2);
        oscillator.connect(volume);
        volume.connect(messageAudioContext.destination);
        oscillator.start(startAt);
        oscillator.stop(startAt + 0.21);
    }

    function incomingMessagePreview(message) {
        if (message.content) {
            return message.content.slice(0, 120);
        }
        if (message.attachmentType === "IMAGE") {
            return t("imageMessage");
        }
        if (message.attachmentType === "VOICE") {
            return t("voiceMessage");
        }
        if (message.attachmentType === "DOCUMENT") {
            return message.attachmentName || t("documentMessage");
        }
        return t("newMessage");
    }

    function notifyIncomingMessage(message) {
        const conversation = conversations.find((item) => item.id === message.conversationId);
        const isFocused = document.visibilityState === "visible" && document.hasFocus();
        const isViewingMessage = isFocused && activeConversation?.id === message.conversationId;
        if (isViewingMessage) {
            return;
        }

        playMessageSound();
        const senderName = message.senderName || t("newMessage");
        const conversationName = conversation ? conversationTitle(conversation) : t("messages");
        const preview = incomingMessagePreview(message);
        if (isFocused) {
            showMessageNotificationToast(message, senderName, conversationName, preview);
            return;
        }
        if ("Notification" in window && window.Notification.permission === "granted") {
            const notification = new window.Notification(
                conversation?.type === "DIRECT" ? senderName : `${senderName} · ${conversationName}`,
                { body: t("newMessage"), tag: `message-${message.id || message.conversationId}` });
            notification.onclick = () => {
                window.focus();
                notification.close();
                if (conversation) {
                    selectConversation(conversation);
                }
            };
        }
    }

    function showMessageNotificationToast(message, senderName, conversationName, preview) {
        document.getElementById("message-toast-title").textContent =
            `${senderName} · ${conversationName}`;
        document.getElementById("message-toast-body").textContent = preview;
        messageNotificationToast.dataset.conversationId = message.conversationId || "";
        messageNotificationToast.hidden = false;
        window.clearTimeout(messageToastTimer);
        messageToastTimer = window.setTimeout(hideMessageNotificationToast, 6000);
    }

    function hideMessageNotificationToast() {
        messageNotificationToast.hidden = true;
        window.clearTimeout(messageToastTimer);
    }

    let activeConversationMessages = [];

    function initializeTheme() {
        const savedTheme = localStorage.getItem(THEME_KEY);
        const systemPrefersDark = window.matchMedia("(prefers-color-scheme: dark)").matches;
        applyTheme(savedTheme === "light" || savedTheme === "dark"
            ? savedTheme
            : (systemPrefersDark ? "dark" : "light"));
    }

    function applyTheme(theme) {
        document.documentElement.dataset.theme = theme;
        document.querySelectorAll(".theme-toggle").forEach((button) => {
            const dark = theme === "dark";
            button.setAttribute("aria-label", dark ? "Switch to light mode" : "Switch to dark mode");
            button.title = dark ? "Switch to light mode" : "Switch to dark mode";
            button.innerHTML = dark
                ? '<i class="bi bi-sun" aria-hidden="true"></i>'
                : '<i class="bi bi-moon-stars" aria-hidden="true"></i>';
        });
        document.querySelector('meta[name="theme-color"]').content =
            theme === "dark" ? "#11191d" : "#f2f5f8";
    }

    function bindInterface() {
        notificationSoundToggle.checked = messageSoundEnabled;
        enableNotificationsButton.addEventListener("click", requestBrowserNotifications);
        notificationSoundToggle.addEventListener("change", () => {
            messageSoundEnabled = notificationSoundToggle.checked;
            localStorage.setItem(MESSAGE_SOUND_KEY, String(messageSoundEnabled));
            if (messageSoundEnabled) {
                initializeMessageAudio();
            }
        });
        messageNotificationToast.addEventListener("click", () => {
            const conversation = conversations.find(
                (item) => item.id === messageNotificationToast.dataset.conversationId);
            hideMessageNotificationToast();
            if (conversation) {
                selectConversation(conversation);
            }
        });
        document.addEventListener("pointerdown", initializeMessageAudio, { once: true });
        document.addEventListener("keydown", initializeMessageAudio, { once: true });

        document.querySelectorAll(".language-toggle").forEach((button) => {
            button.addEventListener("click", () => applyLanguage(language === "en" ? "sw" : "en"));
        });
        document.querySelectorAll(".theme-toggle").forEach((button) => {
            button.addEventListener("click", () => {
                const next = document.documentElement.dataset.theme === "dark" ? "light" : "dark";
                localStorage.setItem(THEME_KEY, next);
                applyTheme(next);
            });
        });

        document.querySelectorAll("[data-auth-view]").forEach((button) => {
            button.addEventListener("click", () => showAuthView(button.dataset.authView));
        });
        loginForm.addEventListener("submit", signIn);
        registerForm.addEventListener("submit", register);
        forgotPasswordForm.addEventListener("submit", requestPasswordReset);
        resetPasswordForm.addEventListener("submit", completePasswordReset);
        document.getElementById("forgot-password-link").addEventListener("click", () => {
            document.getElementById("forgot-email").value =
                document.getElementById("login-email").value.trim();
            clearAuthFeedback();
            showAuthView("forgot");
        });
        document.querySelectorAll("[data-password-toggle]").forEach((button) => {
            button.addEventListener("click", () => {
                const passwordInput = document.getElementById(button.dataset.passwordTarget);
                passwordInput.type = passwordInput.type === "password" ? "text" : "password";
                updatePasswordToggle(button);
                passwordInput.focus();
            });
        });
        document.getElementById("resend-verification").addEventListener("click", resendVerification);

        document.querySelectorAll(".filter-button").forEach((button) => {
            button.addEventListener("click", () => {
                currentFilter = button.dataset.filter;
                document.querySelectorAll(".filter-button").forEach((item) => {
                    item.classList.toggle("is-active", item === button);
                });
                renderConversations();
            });
        });

        document.getElementById("add-direct-button").addEventListener("click", openDirectDialog);
        document.getElementById("empty-new-direct").addEventListener("click", openDirectDialog);
        document.getElementById("create-group-button").addEventListener("click", openGroupDialog);
        document.getElementById("close-group-dialog").addEventListener("click", () => groupDialog.close());
        document.getElementById("group-form").addEventListener("submit", createGroup);
        document.getElementById("conversation-add-members-button")
            .addEventListener("click", openAddMembersDialog);
        document.getElementById("close-add-members-dialog")
            .addEventListener("click", () => addMembersDialog.close());
        document.getElementById("add-members-form").addEventListener("submit", addGroupMembers);
        document.getElementById("close-group-management-dialog")
            .addEventListener("click", () => groupManagementDialog.close());
        document.getElementById("leave-group-button").addEventListener("click", leaveCurrentGroup);
        document.getElementById("close-forward-dialog")
            .addEventListener("click", () => forwardDialog.close());
        document.getElementById("forward-form").addEventListener("submit", forwardSelectedMessage);
        document.addEventListener("visibilitychange", () => {
            if (document.visibilityState === "visible" && connected && activeConversation) {
                markMessagesRead(activeConversationMessages);
            }
        });
        document.getElementById("profile-button").addEventListener("click", () => profileDialog.showModal());
        document.getElementById("account-details-button").addEventListener("click", () => profileDialog.showModal());
        document.getElementById("conversation-info-button").addEventListener("click", showConversationInfo);
        document.getElementById("logout-button").addEventListener("click", signOut);
        document.getElementById("mobile-back").addEventListener("click", closeMobileConversation);
        emojiToggle.addEventListener("click", toggleEmojiPicker);
        emojiPicker.addEventListener("click", insertEmoji);
        document.addEventListener("click", (event) => {
            if (!emojiPicker.contains(event.target) && !emojiToggle.contains(event.target)) {
                closeEmojiPicker();
            }
        });
        document.addEventListener("keydown", (event) => {
            if (event.key === "Escape") {
                closeEmojiPicker();
            }
        });

        messageInput.addEventListener("input", () => {
            updateCharacterCount();
            resizeComposer();
            updateSendButton();
            updateTyping();
        });
        messageInput.addEventListener("keydown", (event) => {
            if (event.key === "Enter" && !event.shiftKey && !event.isComposing) {
                event.preventDefault();
                messageForm.requestSubmit();
            }
        });
        messageForm.addEventListener("submit", sendMessage);
        attachImageButton.addEventListener("click", () => imageInput.click());
        imageInput.addEventListener("change", handleImageSelection);
        shareDocumentButton.addEventListener("click", () => documentInput.click());
        documentInput.addEventListener("change", handleDocumentSelection);
        recordVoiceButton.addEventListener("click", toggleVoiceRecording);
        profilePictureInput.addEventListener("change", selectProfilePicture);
        uploadProfilePictureButton.addEventListener("click", uploadProfilePicture);
        changePasswordForm.addEventListener("submit", changeAccountPassword);
        editProfileForm.addEventListener("submit", updateAccountProfile);

        const messageList = document.getElementById("message-list");
        messageList.addEventListener("scroll", () => {
            if (isNearBottom()) {
                unseenMessages = 0;
                document.getElementById("new-messages-button").hidden = true;
            }
        });
        document.getElementById("new-messages-button").addEventListener("click", () => {
            unseenMessages = 0;
            document.getElementById("new-messages-button").hidden = true;
            scrollToBottom();
        });

        window.addEventListener("pagehide", () => {
            stopVoiceRecording(false);
            if (recordingStream) {
                recordingStream.getTracks().forEach(track => track.stop());
                recordingStream = null;
            }
            if (stompClient) {
                stompClient.deactivate();
            }
        });
    }

    async function bootstrap() {
        const params = new URLSearchParams(window.location.search);
        const resetToken = params.get("reset");
        if (resetToken) {
            passwordResetToken = resetToken;
            window.history.replaceState({}, "", window.location.pathname);
            clearAuthForms();
            authScreen.hidden = false;
            showAuthView("reset");
            return;
        }

        const verificationToken = params.get("verify");
        if (verificationToken) {
            try {
                await api("/api/auth/verify-email", {
                    method: "POST",
                    body: JSON.stringify({ token: verificationToken })
                });
                showAuthFeedback(t("verificationSuccess"));
                showAuthView("login");
            } catch (error) {
                showAuthFeedback(localizeError(error.message), true);
            } finally {
                window.history.replaceState({}, "", window.location.pathname);
            }
        }

        try {
            currentUser = await api("/api/auth/me");
            await enterChat();
        } catch (error) {
            if (error.status !== 401) {
                showAuthFeedback(localizeError(error.message), true);
            }
            authScreen.hidden = false;
        }
    }

    async function api(url, options = {}) {
        const method = (options.method || "GET").toUpperCase();
        const headers = new Headers(options.headers || {});
        if (options.body && !(options.body instanceof FormData) && !headers.has("Content-Type")) {
            headers.set("Content-Type", "application/json");
        }

        if (!["GET", "HEAD", "OPTIONS", "TRACE"].includes(method)) {
            const csrfResponse = await fetch("/api/csrf", { credentials: "same-origin" });
            if (!csrfResponse.ok) {
                throw new ApiError(t("requestFailed", { status: csrfResponse.status }), csrfResponse.status);
            }
            const csrf = await csrfResponse.json();
            headers.set(csrf.headerName, csrf.token);
        }

        const response = await fetch(url, {
            ...options,
            method,
            headers,
            credentials: "same-origin"
        });
        let data = null;
        const responseType = response.headers.get("content-type") || "";
        if (responseType.includes("application/json")) {
            data = await response.json();
        }
        if (!response.ok) {
            const message = data && (data.message || data.detail || data.title);
            throw new ApiError(message || t("requestFailed", { status: response.status }), response.status);
        }
        return data;
    }

    async function signIn(event) {
        event.preventDefault();
        clearAuthFeedback();
        document.getElementById("resend-verification").hidden = true;
        const values = new FormData(loginForm);
        try {
            await api("/api/auth/login", {
                method: "POST",
                body: JSON.stringify({
                    email: values.get("email"),
                    password: values.get("password")
                })
            });
            clearAuthForms();
            currentUser = await api("/api/auth/me");
            await enterChat();
        } catch (error) {
            showAuthFeedback(localizeError(error.message), true);
            if (error.message.includes("Verify your email")) {
                document.getElementById("resend-verification").hidden = false;
            }
        }
    }

    async function register(event) {
        event.preventDefault();
        clearAuthFeedback();
        const values = new FormData(registerForm);
        const payload = {
            firstName: values.get("firstName"),
            lastName: values.get("lastName"),
            email: values.get("email"),
            password: values.get("password"),
            confirmPassword: values.get("confirmPassword")
        };
        if (payload.password !== payload.confirmPassword) {
            showAuthFeedback(t("passwordMismatch"), true);
            return;
        }

        try {
            await api("/api/auth/register", {
                method: "POST",
                body: JSON.stringify(payload)
            });
            document.getElementById("login-email").value = payload.email;
            showAuthView("login");
            showAuthFeedback(t("registrationSuccess"));
            registerForm.reset();
            resetPasswordToggles(registerForm);
        } catch (error) {
            if (error.status === 503) {
                document.getElementById("login-email").value = payload.email;
                showAuthView("login");
                document.getElementById("resend-verification").hidden = false;
            }
            showAuthFeedback(localizeError(error.message), true);
        }
    }

    async function resendVerification() {
        const email = document.getElementById("login-email").value.trim();
        if (!email) {
            showAuthFeedback(t("email"), true);
            return;
        }
        try {
            const result = await api("/api/auth/resend-verification", {
                method: "POST",
                body: JSON.stringify({ email })
            });
            showAuthFeedback(localizeError(result.message));
        } catch (error) {
            showAuthFeedback(localizeError(error.message), true);
        }
    }

    async function requestPasswordReset(event) {
        event.preventDefault();
        clearAuthFeedback();
        try {
            const result = await api("/api/auth/request-password-reset", {
                method: "POST",
                body: JSON.stringify({ email: document.getElementById("forgot-email").value.trim() })
            });
            showAuthFeedback(localizeError(result.message));
        } catch (error) {
            showAuthFeedback(localizeError(error.message), true);
        }
    }

    async function completePasswordReset(event) {
        event.preventDefault();
        clearAuthFeedback();
        const values = new FormData(resetPasswordForm);
        const password = values.get("password");
        const confirmPassword = values.get("confirmPassword");
        if (password !== confirmPassword) {
            showAuthFeedback(t("passwordMismatch"), true);
            return;
        }
        try {
            await api("/api/auth/reset-password", {
                method: "POST",
                body: JSON.stringify({
                    token: passwordResetToken,
                    password,
                    confirmPassword
                })
            });
            passwordResetToken = null;
            clearAuthForms();
            showAuthView("login");
            showAuthFeedback(t("passwordResetSuccess"));
        } catch (error) {
            showAuthFeedback(localizeError(error.message), true);
        }
    }

    function clearAuthForms() {
        [loginForm, registerForm, forgotPasswordForm, resetPasswordForm]
            .forEach((form) => form.reset());
        [loginForm, registerForm, forgotPasswordForm, resetPasswordForm]
            .forEach(resetPasswordToggles);
    }

    function resetPasswordToggles(form) {
        form.querySelectorAll("[data-password-toggle]").forEach((button) => {
            document.getElementById(button.dataset.passwordTarget).type = "password";
            updatePasswordToggle(button);
        });
    }

    function showAuthView(view) {
        if (view !== "reset") {
            passwordResetToken = null;
        }
        loginForm.hidden = view !== "login";
        registerForm.hidden = view !== "register";
        forgotPasswordForm.hidden = view !== "forgot";
        resetPasswordForm.hidden = view !== "reset";
        authTabs.hidden = view === "forgot" || view === "reset";
        const loginMode = view === "login";
        const registerMode = view === "register";
        document.getElementById("sign-in-tab").classList.toggle("is-active", loginMode);
        document.getElementById("register-tab").classList.toggle("is-active", registerMode);
        document.getElementById("sign-in-tab").setAttribute("aria-selected", String(loginMode));
        document.getElementById("register-tab").setAttribute("aria-selected", String(registerMode));
        document.getElementById("resend-verification").hidden = true;
    }

    async function enterChat() {
        authScreen.hidden = true;
        chatApp.hidden = false;
        updateProfile();
        if (!window.StompJs || !window.SockJS) {
            showChatFeedback(t("genericError"), true);
            return;
        }

        try {
            conversations = await api("/api/conversations");
            contacts = await api("/api/contacts");
            await refreshPresence();
            renderConversations();
            connect();
        } catch (error) {
            showChatFeedback(localizeError(error.message), true);
        }
    }

    function updateProfile() {
        const name = `${currentUser.firstName} ${currentUser.lastName}`;
        const initials = `${Array.from(currentUser.firstName)[0] || ""}${Array.from(currentUser.lastName)[0] || ""}`
            .toLocaleUpperCase();
        document.getElementById("profile-name").textContent = name;
        const pictureUrl = currentUser.profilePictureUrl || null;
        setAvatar(document.getElementById("profile-avatar"), initials, currentUser.email, pictureUrl);
        document.getElementById("sidebar-name").textContent = name;
        document.getElementById("sidebar-email").textContent = currentUser.email;
        setAvatar(document.getElementById("sidebar-avatar"), initials, currentUser.email, pictureUrl);
        document.getElementById("admin-dashboard-link").hidden = currentUser.role !== "ADMIN";
        document.getElementById("dialog-name").textContent = name;
        document.getElementById("dialog-email").textContent = currentUser.email;
        document.getElementById("profile-first-name").value = currentUser.firstName;
        document.getElementById("profile-last-name").value = currentUser.lastName;
        setAvatar(document.getElementById("dialog-avatar"), initials, currentUser.email,
            profilePicturePreviewUrl || pictureUrl);
    }

    function setAvatar(element, initials, colorSeed, imageUrl) {
        element.replaceChildren();
        element.style.backgroundColor = colorFor(colorSeed);
        element.textContent = initials;
        element.classList.remove("has-profile-photo");
        if (!isSafeProfilePictureUrl(imageUrl)) {
            return;
        }

        const image = document.createElement("img");
        image.className = "avatar-photo";
        image.src = imageUrl;
        image.alt = "";
        image.setAttribute("aria-hidden", "true");
        image.addEventListener("error", () => {
            image.remove();
            element.classList.remove("has-profile-photo");
            element.textContent = initials;
        }, { once: true });
        element.textContent = "";
        element.classList.add("has-profile-photo");
        element.append(image);
    }

    function updateVoiceButtonLabel() {
        const recording = Boolean(mediaRecorder && mediaRecorder.state === "recording");
        const label = t(recording ? "stopRecording" : "recordVoice");
        const buttonLabel = recordVoiceButton.querySelector("span");
        if (buttonLabel) {
            buttonLabel.textContent = label;
        }
        const icon = recordVoiceButton.querySelector("i");
        if (icon) {
            icon.className = recording ? "bi bi-stop-fill" : "bi bi-mic";
        }
        recordVoiceButton.title = label;
        recordVoiceButton.setAttribute("aria-label", label);
        recordVoiceButton.classList.toggle("is-recording", recording);
        recordingIndicator.hidden = !recording;
    }

    function updateMediaButtons() {
        const conversationReady = Boolean(connected && activeConversation);
        const recording = Boolean(mediaRecorder && mediaRecorder.state === "recording");
        attachImageButton.disabled = !conversationReady || uploadingMedia;
        shareDocumentButton.disabled = !conversationReady || uploadingMedia;
        recordVoiceButton.disabled = uploadingMedia || requestingMicrophone || (!conversationReady && !recording)
            || (!recording && (typeof MediaRecorder === "undefined"
                || !navigator.mediaDevices || !navigator.mediaDevices.getUserMedia));
        updateVoiceButtonLabel();
    }

    function showSettingsFeedback(message, isError, targetId) {
        const feedback = document.getElementById(targetId);
        feedback.textContent = message;
        feedback.hidden = !message;
        feedback.classList.toggle("is-error", Boolean(isError));
    }

    function handleImageSelection() {
        const file = imageInput.files && imageInput.files[0];
        if (!file) {
            return;
        }
        void uploadConversationMedia(file, "image");
    }

    function handleDocumentSelection() {
        const file = documentInput.files && documentInput.files[0];
        if (file) {
            void uploadConversationMedia(file, "document");
        }
    }

    async function uploadConversationMedia(file, mediaType) {
        if (!activeConversation || !connected) {
            showChatFeedback(t("connectionLost"), true);
            return;
        }

        const limit = mediaType === "image" ? MAX_CHAT_IMAGE_BYTES
            : mediaType === "document" ? MAX_DOCUMENT_BYTES : MAX_VOICE_BYTES;
        if (file.size > limit) {
            const errorKey = mediaType === "image" ? "imageTooLarge"
                : mediaType === "document" ? "documentTooLarge" : "voiceTooLarge";
            showChatFeedback(t(errorKey), true);
            if (mediaType === "image") {
                imageInput.value = "";
            } else if (mediaType === "document") {
                documentInput.value = "";
            }
            return;
        }

        const conversationId = activeConversation.id;
        const formData = new FormData();
        formData.append("file", file);
        uploadingMedia = true;
        updateMediaButtons();
        updateSendButton();
        try {
            const sentMessage = await api(`/api/conversations/${conversationId}/media`, {
                method: "POST",
                body: formData
            });
            if (sentMessage) {
                handleIncoming(JSON.stringify(sentMessage));
            }
            const sentKey = mediaType === "image" ? "imageSent"
                : mediaType === "document" ? "documentSent" : "voiceSent";
            showChatFeedback(t(sentKey), false);
        } catch (error) {
            showChatFeedback(localizeError(error.message), true);
        } finally {
            uploadingMedia = false;
            imageInput.value = "";
            documentInput.value = "";
            updateMediaButtons();
            updateSendButton();
        }
    }

    async function toggleVoiceRecording() {
        if (mediaRecorder && mediaRecorder.state === "recording") {
            stopVoiceRecording(true);
            return;
        }
        if (!activeConversation || !connected) {
            showChatFeedback(t("connectionLost"), true);
            return;
        }
        if (typeof MediaRecorder === "undefined" || !navigator.mediaDevices
            || !navigator.mediaDevices.getUserMedia) {
            showChatFeedback(t("microphoneUnavailable"), true);
            return;
        }

        const targetConversationId = activeConversation.id;
        requestingMicrophone = true;
        updateMediaButtons();
        let stream = null;
        try {
            stream = await navigator.mediaDevices.getUserMedia({ audio: true });
            if (!activeConversation || activeConversation.id !== targetConversationId) {
                stream.getTracks().forEach(track => track.stop());
                requestingMicrophone = false;
                updateMediaButtons();
                return;
            }
            const mimeType = ["audio/webm;codecs=opus", "audio/ogg;codecs=opus", "audio/mp4"]
                .find(type => typeof MediaRecorder.isTypeSupported === "function"
                    && MediaRecorder.isTypeSupported(type));
            const recorder = mimeType ? new MediaRecorder(stream, { mimeType }) : new MediaRecorder(stream);
            mediaRecorder = recorder;
            recordingStream = stream;
            recordingChunks = [];
            discardRecording = false;
            recordingConversationId = activeConversation.id;
            recorder.addEventListener("dataavailable", event => {
                if (event.data.size) {
                    recordingChunks.push(event.data);
                    if (recordingChunks.reduce((total, chunk) => total + chunk.size, 0) > MAX_VOICE_BYTES) {
                        discardRecording = true;
                        showChatFeedback(t("voiceTooLarge"), true);
                        stopVoiceRecording(false);
                    }
                }
            });
            recorder.addEventListener("error", () => {
                discardRecording = true;
                showChatFeedback(t("genericError"), true);
                stopVoiceRecording(false);
            });
            recorder.addEventListener("stop", finishVoiceRecording, { once: true });
            recorder.start(500);
            recordingStartedAt = Date.now();
            requestingMicrophone = false;
            updateMediaButtons();
            recordingTimerInterval = window.setInterval(updateRecordingTimer, 500);
            updateRecordingTimer();
        } catch (error) {
            showChatFeedback(error.name === "NotAllowedError" ? t("microphonePermission") : t("genericError"), true);
            if (stream) {
                stream.getTracks().forEach(track => track.stop());
            }
            mediaRecorder = null;
            recordingStream = null;
            requestingMicrophone = false;
            updateMediaButtons();
        }
    }

    function stopVoiceRecording(shouldSend) {
        if (!mediaRecorder || mediaRecorder.state !== "recording") {
            return;
        }
        discardRecording = !shouldSend;
        mediaRecorder.stop();
    }

    async function finishVoiceRecording() {
        const recorder = mediaRecorder;
        if (!recorder) {
            return;
        }
        if (recordingStream) {
            recordingStream.getTracks().forEach(track => track.stop());
            recordingStream = null;
        }
        if (recordingTimerInterval !== null) {
            window.clearInterval(recordingTimerInterval);
            recordingTimerInterval = null;
        }
        const sendRecording = !discardRecording;
        const chunks = recordingChunks;
        const conversationId = recordingConversationId;
        const mimeType = (recorder.mimeType || (chunks[0] && chunks[0].type) || "audio/webm").split(";")[0];
        mediaRecorder = null;
        recordingChunks = [];
        recordingConversationId = null;
        discardRecording = false;
        recordingTimer.textContent = "00:00";
        recordingStartedAt = 0;
        updateMediaButtons();

        if (!sendRecording || !chunks.length) {
            return;
        }
        const extension = mimeType.includes("ogg") ? "ogg" : mimeType.includes("mp4") ? "m4a" : "webm";
        const file = new File(chunks, `voice-note.${extension}`, { type: mimeType });
        const selectedConversation = activeConversation;
        if (selectedConversation && selectedConversation.id === conversationId) {
            await uploadConversationMedia(file, "audio");
        } else {
            showChatFeedback(t("genericError"), true);
        }
    }

    function updateRecordingTimer() {
        if (!recordingStartedAt) {
            recordingTimer.textContent = "00:00";
            return;
        }
        const elapsed = Math.floor((Date.now() - recordingStartedAt) / 1000);
        const minutes = String(Math.floor(elapsed / 60)).padStart(2, "0");
        const seconds = String(elapsed % 60).padStart(2, "0");
        recordingTimer.textContent = `${minutes}:${seconds}`;
    }

    function selectProfilePicture() {
        const file = profilePictureInput.files && profilePictureInput.files[0];
        if (!file) {
            return;
        }
        if (file.size > MAX_PROFILE_IMAGE_BYTES) {
            showSettingsFeedback(t("profileImageTooLarge"), true, "profile-picture-feedback");
            profilePictureInput.value = "";
            return;
        }
        if (profilePicturePreviewUrl) {
            URL.revokeObjectURL(profilePicturePreviewUrl);
        }
        profilePicturePreviewUrl = URL.createObjectURL(file);
        const initials = `${Array.from(currentUser.firstName)[0] || ""}${Array.from(currentUser.lastName)[0] || ""}`
            .toLocaleUpperCase();
        setAvatar(document.getElementById("dialog-avatar"), initials, currentUser.email, profilePicturePreviewUrl);
        document.getElementById("selected-photo-name").textContent = file.name;
        uploadProfilePictureButton.disabled = false;
        showSettingsFeedback("", false, "profile-picture-feedback");
    }

    async function uploadProfilePicture(event) {
        event.preventDefault();
        const file = profilePictureInput.files && profilePictureInput.files[0];
        if (!file) {
            showSettingsFeedback(t("choosePhoto"), true, "profile-picture-feedback");
            return;
        }
        const formData = new FormData();
        formData.append("file", file);
        const button = uploadProfilePictureButton;
        button.disabled = true;
        try {
            const profilePicture = await api("/api/profile-picture", { method: "POST", body: formData });
            currentUser.profilePictureUrl = profilePicture.profilePictureUrl;
            showSettingsFeedback(t("photoUploaded"), false, "profile-picture-feedback");
            profilePictureInput.value = "";
            document.getElementById("selected-photo-name").textContent = t("noPhotoSelected");
            if (profilePicturePreviewUrl) {
                URL.revokeObjectURL(profilePicturePreviewUrl);
                profilePicturePreviewUrl = null;
            }
            updateProfile();
        } catch (error) {
            updateProfile();
            showSettingsFeedback(localizeError(error.message), true, "profile-picture-feedback");
        } finally {
            button.disabled = false;
        }
    }

    async function updateAccountProfile(event) {
        event.preventDefault();
        const firstName = document.getElementById("profile-first-name").value.trim();
        const lastName = document.getElementById("profile-last-name").value.trim();
        if (!firstName || !lastName) {
            showSettingsFeedback(t("requiredFields"), true, "edit-profile-feedback");
            return;
        }
        const button = editProfileForm.querySelector("button[type='submit']");
        button.disabled = true;
        try {
            const profile = await api("/api/profile", {
                method: "POST",
                body: JSON.stringify({ firstName, lastName })
            });
            currentUser = Object.assign({}, currentUser, profile);
            updateProfile();
            showSettingsFeedback(t("profileUpdated"), false, "edit-profile-feedback");
            renderConversations();
        } catch (error) {
            showSettingsFeedback(localizeError(error.message), true, "edit-profile-feedback");
        } finally {
            button.disabled = false;
        }
    }

    async function changeAccountPassword(event) {
        event.preventDefault();
        const currentPassword = document.getElementById("current-account-password").value;
        const newPassword = document.getElementById("new-account-password").value;
        const confirmPassword = document.getElementById("confirm-account-password").value;
        if (newPassword !== confirmPassword) {
            showSettingsFeedback(t("passwordMismatch"), true, "change-password-feedback");
            return;
        }
        const button = changePasswordForm.querySelector("button[type='submit']");
        button.disabled = true;
        try {
            await api("/api/auth/change-password", {
                method: "POST",
                body: JSON.stringify({ currentPassword, newPassword, confirmPassword })
            });
            showSettingsFeedback(t("passwordUpdated"), false, "change-password-feedback");
            changePasswordForm.reset();
            document.querySelectorAll(".password-toggle").forEach(toggle => {
                toggle.setAttribute("aria-pressed", "false");
                toggle.setAttribute("aria-label", t("showPassword"));
                const icon = toggle.querySelector("i");
                if (icon) {
                    icon.className = "bi bi-eye";
                }
            });
            resetPasswordToggles(changePasswordForm);
        } catch (error) {
            showSettingsFeedback(localizeError(error.message), true, "change-password-feedback");
        } finally {
            button.disabled = false;
        }
    }

    function connect() {
        setConnectionLabel(t("connecting"), "connecting");
        stompClient = new StompJs.Client({
            webSocketFactory: () => new SockJS("/ws"),
            reconnectDelay: 3000,
            heartbeatIncoming: 10000,
            heartbeatOutgoing: 10000,
            onConnect: onConnected,
            onWebSocketClose: () => {
                connected = false;
                clearPendingMessage();
                updateConnectionStatus(false);
                updateSendButton();
            },
            onWebSocketError: () => {
                connected = false;
                clearPendingMessage();
                updateConnectionStatus(false);
                updateSendButton();
            },
            onStompError: (frame) => {
                connected = false;
                clearPendingMessage();
                updateConnectionStatus(false);
                showChatFeedback(localizeError(frame.headers.message || t("genericError")), true);
                updateSendButton();
            }
        });
        stompClient.activate();
    }

    function onConnected() {
        updateConnectionStatus(true);
        typingSent = false;
        activeSubscriptions.clear();
        clearChatFeedback();

        stompClient.subscribe("/topic/public", (frame) => handleIncoming(frame.body));
        stompClient.subscribe("/topic/users", (frame) => handleUserCount(frame.body));
        stompClient.subscribe("/topic/presence", (frame) => handlePresence(frame.body));
        stompClient.subscribe("/topic/typing", (frame) => handleTyping(frame.body));
        stompClient.subscribe("/user/queue/errors", (frame) => handleServerError(frame.body));
        stompClient.subscribe("/user/queue/conversation-updates",
            (frame) => handleConversationUpdate(frame.body));
        stompClient.subscribe("/user/queue/receipt-updates",
            (frame) => handleReceiptUpdate(frame.body));
        conversations
            .filter((conversation) => conversation.type !== "PUBLIC_GROUP")
            .forEach(subscribeToConversation);

        // The server identifies this session from the authenticated HTTP session.
        stompClient.publish({ destination: "/app/chat.join", body: "{}" });
        updateSendButton();
    }

    function subscribeToConversation(conversation) {
        if (!connected || !stompClient || conversation.type === "PUBLIC_GROUP") {
            return;
        }
        if (activeSubscriptions.has(conversation.id)) {
            return;
        }
        const base = `/user/queue/conversations/${conversation.id}`;
        stompClient.subscribe(base, (frame) => handleIncoming(frame.body));
        stompClient.subscribe(`${base}/typing`, (frame) => handleTyping(frame.body));
        activeSubscriptions.add(conversation.id);
    }

    function renderConversations() {
        conversationList.replaceChildren();
        const visible = conversations.filter((conversation) => currentFilter === "GROUPS"
            ? conversation.type === "PUBLIC_GROUP" || conversation.type === "GROUP"
            : conversation.type === "DIRECT");

        if (visible.length === 0) {
            const empty = document.createElement("p");
            empty.className = "conversation-list-empty";
            empty.textContent = t("noConversations");
            conversationList.append(empty);
            return;
        }

        visible.forEach((conversation) => {
            const item = document.createElement("button");
            item.type = "button";
            item.disabled = !connected;
            item.className = "conversation-item";
            item.classList.toggle("is-active", activeConversation?.id === conversation.id);
            item.setAttribute("role", "listitem");
            item.addEventListener("click", () => selectConversation(conversation));

            const icon = document.createElement("span");
            icon.className = "conversation-icon";
            const iconElement = document.createElement("i");
            iconElement.className = conversationIcon(conversation);
            iconElement.setAttribute("aria-hidden", "true");
            icon.append(iconElement);

            const copy = document.createElement("span");
            copy.className = "conversation-copy";
            const title = document.createElement("strong");
            title.textContent = conversationTitle(conversation);
            const latest = document.createElement("span");
            latest.textContent = conversation.lastMessage || t("noMessages");
            copy.append(title, latest);
            item.append(icon, copy);
            if (conversation.type === "DIRECT") {
                const other = directConversationOther(conversation);
                const status = document.createElement("span");
                status.className = "presence-dot";
                status.classList.toggle("is-online", Boolean(other && onlineUserIds.has(other.id)));
                status.title = other && onlineUserIds.has(other.id) ? t("online") : t("offline");
                status.setAttribute("aria-label", status.title);
                item.append(status);
            }

            const unread = unreadCounts.get(conversation.id) || 0;
            if (unread > 0) {
                const badge = document.createElement("span");
                badge.className = "unread-badge";
                badge.textContent = String(unread);
                item.append(badge);
            }
            conversationList.append(item);
        });
    }

    async function selectConversation(conversation) {
        if (!connected) {
            showChatFeedback(t("onlineRequired"), true);
            return;
        }
        hideMessageNotificationToast();
        stopTyping();
        stopVoiceRecording(false);
        clearPendingMessage();
        closeEmojiPicker();
        messageInput.value = "";
        updateCharacterCount();
        resizeComposer();
        activeConversation = conversation;
        activeConversationMessages = [];
        typingUsers.forEach((timeout) => window.clearTimeout(timeout));
        typingUsers.clear();
        renderTyping();
        unseenMessages = 0;
        unreadCounts.delete(conversation.id);
        lastSender = null;
        lastMessageType = null;
        document.getElementById("new-messages-button").hidden = true;
        emptyConversation.hidden = true;
        activeConversationPanel.hidden = false;
        chatLayout.classList.add("is-conversation-open");
        chatApp.classList.add("in-conversation");
        document.getElementById("mobile-back").hidden = false;
        messageInput.disabled = !connected;
        emojiToggle.disabled = !connected;
        updateSendButton();
        clearChatFeedback();
        updateConversationHeader(conversation);
        renderConversations();
        messageList.replaceChildren();
        messageEmptyState.hidden = false;
        messageEmptyState.querySelector("strong").textContent = t("loading");

        try {
            const messages = await api(`/api/conversations/${conversation.id}/messages`);
            if (!activeConversation || activeConversation.id !== conversation.id) {
                return;
            }
            activeConversationMessages = messages;
            renderMessages(messages);
            markMessagesRead(messages);
            subscribeToConversation(conversation);
        } catch (error) {
            showChatFeedback(localizeError(error.message), true);
            messageEmptyState.querySelector("strong").textContent = t("genericError");
        }
    }

    function updateConversationHeader(conversation) {
        document.getElementById("conversation-title").textContent = conversationTitle(conversation);
        const subtitle = conversation.type === "PUBLIC_GROUP"
            ? t("publicGroup")
            : conversation.type === "DIRECT"
                ? directStatus(conversation)
                : t("members", { count: conversation.members.length });
        document.getElementById("conversation-subtitle").textContent = subtitle;
        const icon = document.getElementById("conversation-symbol").querySelector("i");
        icon.className = conversationIcon(conversation);
        document.getElementById("conversation-info-button").hidden =
            conversation.type === "PUBLIC_GROUP";
        document.getElementById("conversation-info-button").disabled = !connected;
        document.getElementById("conversation-add-members-button").hidden =
            conversation.type !== "GROUP"
            || !conversation.members.some((member) => member.id === currentUser.id && member.admin);
        document.getElementById("conversation-add-members-button").disabled = !connected;
    }

    function directStatus(conversation) {
        const other = directConversationOther(conversation);
        return other && onlineUserIds.has(other.id) ? t("online") : t("offline");
    }

    function conversationTitle(conversation) {
        if (conversation.type === "PUBLIC_GROUP") {
            return t("publicRoom");
        }
        if (conversation.type === "DIRECT") {
            const other = conversation.members.find((member) => member.id !== currentUser.id);
            return other ? `${other.firstName} ${other.lastName}` : t("directMessages");
        }
        return conversation.name || t("groupChat");
    }

    function conversationIcon(conversation) {
        if (conversation.type === "PUBLIC_GROUP") {
            return "bi bi-globe2";
        }
        return conversation.type === "DIRECT" ? "bi bi-person-fill" : "bi bi-people-fill";
    }

    function renderMessages(messages) {
        messageList.replaceChildren();
        processedMessageIds.clear();
        lastSender = null;
        lastMessageType = null;
        lastRenderedDateKey = null;
        messageEmptyState.hidden = messages.length > 0;
        messages.forEach(renderMessage);
        scrollToBottom(false);
    }

    function renderMessage(message) {
        if (message.type === "JOIN" || message.type === "LEAVE") {
            renderSystemMessage(message);
            return;
        }
        rememberMessage(message.id);

        const senderName = message.senderName || "connectHUB";
        const shouldScroll = isNearBottom();
        const ownMessage = message.senderId === currentUser.id;
        const grouped = lastMessageType === "CHAT" && lastSender === message.senderId;
        const dateKey = messageDateKey(message.timestamp);
        if (dateKey && dateKey !== lastRenderedDateKey) {
            const dateDivider = document.createElement("time");
            dateDivider.className = "message-date-divider";
            dateDivider.dateTime = dateKey;
            dateDivider.textContent = formatMessageDate(message.timestamp);
            messageList.append(dateDivider);
            lastRenderedDateKey = dateKey;
        }
        const row = document.createElement("article");
        row.className = `message-row${ownMessage ? " is-mine" : ""}${grouped ? " is-grouped" : ""}`;
        if (message.id) {
            row.dataset.messageId = message.id;
        }

        const avatar = document.createElement("span");
        avatar.className = "message-avatar";
        setAvatar(avatar, initialOf(senderName), senderName, message.senderProfilePictureUrl || null);
        avatar.setAttribute("aria-hidden", "true");

        const content = document.createElement("div");
        content.className = "message-content";
        const sender = document.createElement("span");
        sender.className = "message-sender";
        sender.textContent = ownMessage ? t("you") : senderName;
        if (message.forwarded) {
            const forwardedLabel = document.createElement("span");
            forwardedLabel.className = "message-forwarded-label";
            forwardedLabel.innerHTML = '<i class="bi bi-arrow-90deg-right" aria-hidden="true"></i>';
            forwardedLabel.append(document.createTextNode(` ${t("forward")}`));
            content.append(sender, forwardedLabel);
        } else {
            content.append(sender);
        }
        const bubble = document.createElement("div");
        bubble.className = "message-bubble";
        if (message.attachmentType === "DOCUMENT" && isSafeMediaUrl(message.attachmentUrl)) {
            const documentLink = document.createElement("a");
            documentLink.className = "message-document";
            documentLink.href = message.attachmentUrl;
            documentLink.download = message.attachmentName || "";
            const documentIcon = document.createElement("i");
            documentIcon.className = "bi bi-file-earmark-text";
            documentIcon.setAttribute("aria-hidden", "true");
            const documentName = document.createElement("span");
            documentName.textContent = message.attachmentName || t("documentFile");
            documentLink.append(documentIcon, documentName);
            bubble.append(documentLink);
        } else if (message.attachmentType === "IMAGE" && isSafeMediaUrl(message.attachmentUrl)) {
            const image = document.createElement("img");
            image.className = "message-image";
            image.src = message.attachmentUrl;
            image.alt = t("imageMessage");
            image.loading = "lazy";
            image.addEventListener("error", () => {
                image.replaceWith(document.createTextNode(t("attachmentUnavailable")));
            }, { once: true });
            bubble.append(image);
        } else if (message.attachmentType === "VOICE" && isSafeMediaUrl(message.attachmentUrl)) {
            const audio = document.createElement("audio");
            audio.className = "message-audio";
            audio.controls = true;
            audio.preload = "metadata";
            audio.src = message.attachmentUrl;
            audio.setAttribute("aria-label", t("voiceMessage"));
            audio.addEventListener("error", () => {
                audio.replaceWith(document.createTextNode(t("attachmentUnavailable")));
            }, { once: true });
            bubble.append(audio);
        }
        if (message.content) {
            const caption = document.createElement("span");
            caption.className = "message-caption";
            caption.textContent = message.content;
            bubble.append(caption);
        }
        if (!bubble.childNodes.length) {
            bubble.textContent = message.content || t("attachmentUnavailable");
        }
        const time = document.createElement("time");
        time.className = "message-time";
        time.dateTime = message.timestamp || "";
        time.textContent = formatTime(message.timestamp);
        const metadata = document.createElement("span");
        metadata.className = "message-metadata";
        metadata.append(time);
        if (ownMessage) {
            const receipt = document.createElement("span");
            receipt.className = "message-receipt";
            receipt.dataset.messageId = message.id || "";
            renderReceiptStatus(receipt, message);
            metadata.append(receipt);
        }
        content.append(bubble, metadata);
        const forwardButton = document.createElement("button");
        forwardButton.type = "button";
        forwardButton.className = "message-forward-button";
        forwardButton.textContent = t("forward");
        forwardButton.disabled = !connected;
        forwardButton.addEventListener("click", () => openForwardDialog(message));
        content.append(forwardButton);
        row.append(avatar, content);
        messageList.append(row);

        messageEmptyState.hidden = true;
        lastSender = message.senderId;
        lastMessageType = "CHAT";
        afterMessageAdded(shouldScroll);
    }

    function isSafeMediaUrl(value) {
        return typeof value === "string"
            && value.startsWith("/api/media/")
            && !value.startsWith("//")
            && !value.includes("..");
    }

    function isSafeProfilePictureUrl(value) {
        return typeof value === "string"
            && /^\/api\/users\/[0-9a-f-]+\/profile-picture$/i.test(value);
    }

    function rememberMessage(id) {
        if (!id) {
            return;
        }
        processedMessageIds.add(id);
        if (processedMessageIds.size > 1000) {
            processedMessageIds.delete(processedMessageIds.values().next().value);
        }
    }

    function renderSystemMessage(message) {
        const name = message.senderName || "";
        const item = document.createElement("div");
        item.className = "system-message";
        item.textContent = message.type === "JOIN"
            ? t("joined", { name })
            : t("left", { name });
        const shouldScroll = isNearBottom();
        messageList.append(item);
        lastSender = null;
        lastMessageType = "SYSTEM";
        afterMessageAdded(shouldScroll);
    }

    function afterMessageAdded(shouldScroll) {
        if (shouldScroll) {
            scrollToBottom();
        } else {
            unseenMessages += 1;
            const button = document.getElementById("new-messages-button");
            button.querySelector("span").textContent = `${t("newMessages")} (${unseenMessages})`;
            button.hidden = false;
        }
    }

    function handleIncoming(body) {
        const message = parseJson(body);
        if (!message) {
            return;
        }
        if (message.id && processedMessageIds.has(message.id)) {
            return;
        }
        rememberMessage(message.id);
        if (message.type === "CHAT" && message.senderId !== currentUser.id) {
            notifyIncomingMessage(message);
        }
        if (message.type === "CHAT"
                && message.senderId === currentUser.id
                && message.conversationId === pendingMessageConversationId
                && message.content === pendingMessage) {
            if (messageInput.value === pendingMessage) {
                clearMessageInput();
            }
            clearPendingMessage();
            updateSendButton();
        }
        if (activeConversation?.id === message.conversationId) {
            renderMessage(message);
            if (message.type === "CHAT") {
                activeConversationMessages.push(message);
            }
        } else if (message.type === "CHAT") {
            unreadCounts.set(message.conversationId,
                (unreadCounts.get(message.conversationId) || 0) + 1);
        }
        if (message.type === "CHAT") {
            if (message.senderId !== currentUser.id && message.recipientCount > 0) {
                if (activeConversation?.id === message.conversationId
                        && document.visibilityState === "visible") {
                    markMessagesRead([message]);
                } else {
                    markMessagesDelivered([message]);
                }
            }
            const conversation = conversations.find((item) => item.id === message.conversationId);
            if (conversation) {
                conversation.lastMessage = message.attachmentType === "IMAGE"
                    ? t("imageMessage")
                    : message.attachmentType === "VOICE" ? t("voiceMessage")
                        : message.attachmentType === "DOCUMENT" ? message.attachmentName
                            : message.content;
                conversation.updatedAt = message.timestamp;
                conversations.sort((first, second) =>
                    new Date(second.updatedAt) - new Date(first.updatedAt));
            }
        }
        renderConversations();
    }

    function markMessagesDelivered(messagesToMark) {
        markMessageReceipts(messagesToMark, "delivered");
    }

    function markMessagesRead(messagesToMark) {
        if (document.visibilityState !== "visible") {
            markMessagesDelivered(messagesToMark);
            return;
        }
        markMessageReceipts(messagesToMark, "read");
    }

    function markMessageReceipts(messagesToMark, receiptType) {
        if (!connected || !messagesToMark.length) {
            return;
        }
        const conversationId = messagesToMark[0].conversationId;
        const messageIds = Array.from(new Set(messagesToMark
            .filter((message) => message.senderId !== currentUser.id && message.id)
            .map((message) => message.id)));
        if (!messageIds.length) {
            return;
        }
        void api(`/api/conversations/${conversationId}/receipts/${receiptType}`, {
            method: "POST",
            body: JSON.stringify({ messageIds })
        }).catch((error) => showChatFeedback(localizeError(error.message), true));
    }

    function handleReceiptUpdate(body) {
        const receipt = parseJson(body);
        if (!receipt || !receipt.messageId) {
            return;
        }
        document.querySelectorAll(".message-receipt").forEach((element) => {
            if (element.dataset.messageId === receipt.messageId) {
                renderReceiptStatus(element, receipt);
            }
        });
    }

    function renderReceiptStatus(element, receipt) {
        const total = Number(receipt.recipientCount) || 0;
        const delivered = Number(receipt.deliveredCount) || 0;
        const read = Number(receipt.readCount) || 0;
        const allRead = total > 0 && read >= total;
        const allDelivered = total > 0 && delivered >= total;
        element.textContent = allDelivered ? "✓✓" : "✓";
        element.classList.toggle("is-delivered", allDelivered);
        element.classList.toggle("is-read", allRead);
        element.title = allRead
            ? t("messageReadBy", { read, total })
            : allDelivered ? t("messageDelivered") : t("messageSent");
        element.setAttribute("aria-label", element.title);
    }

    function isNearBottom() {
        return messageList.scrollHeight - messageList.scrollTop - messageList.clientHeight < 70;
    }

    function scrollToBottom(smooth = true) {
        window.requestAnimationFrame(() => {
            messageList.scrollTo({
                top: messageList.scrollHeight,
                behavior: smooth ? "smooth" : "auto"
            });
        });
    }

    function updateCharacterCount() {
        const length = messageInput.value.length;
        characterCount.textContent = `${length} / ${MAX_MESSAGE_LENGTH}`;
        characterCount.classList.toggle("is-near-limit", length >= 450 && length < MAX_MESSAGE_LENGTH);
        characterCount.classList.toggle("is-at-limit", length >= MAX_MESSAGE_LENGTH);
    }

    function resizeComposer() {
        messageInput.style.height = "auto";
        messageInput.style.height = `${Math.min(messageInput.scrollHeight, 115)}px`;
    }

    function renderEmojiPicker() {
        emojiPicker.replaceChildren();
        emojiCharacters.forEach((emoji) => {
            const button = document.createElement("button");
            button.type = "button";
            button.className = "emoji-option";
            button.textContent = emoji;
            button.setAttribute("aria-label", `${t("insertEmoji")} ${emoji}`);
            button.title = `${t("insertEmoji")} ${emoji}`;
            emojiPicker.append(button);
        });
    }

    function toggleEmojiPicker() {
        emojiPicker.hidden = !emojiPicker.hidden;
        emojiToggle.setAttribute("aria-expanded", String(!emojiPicker.hidden));
    }

    function closeEmojiPicker() {
        emojiPicker.hidden = true;
        emojiToggle.setAttribute("aria-expanded", "false");
    }

    function insertEmoji(event) {
        const button = event.target.closest(".emoji-option");
        if (!button || !emojiPicker.contains(button)) {
            return;
        }
        const start = messageInput.selectionStart;
        const end = messageInput.selectionEnd;
        const updatedLength = messageInput.value.length - (end - start) + button.textContent.length;
        if (updatedLength > MAX_MESSAGE_LENGTH) {
            showChatFeedback(t("messageTooLong"), true);
            return;
        }
        messageInput.setRangeText(button.textContent, start, end, "end");
        messageInput.dispatchEvent(new Event("input", { bubbles: true }));
        messageInput.focus();
        closeEmojiPicker();
    }

    function clearMessageInput() {
        messageInput.value = "";
        updateCharacterCount();
        resizeComposer();
        stopTyping();
        updateSendButton();
        clearChatFeedback();
    }

    function clearPendingMessage() {
        pendingMessage = null;
        pendingMessageConversationId = null;
    }

    function updateSendButton() {
        sendButton.disabled = !connected || !activeConversation
            || !messageInput.value.trim()
            || messageInput.value.length > MAX_MESSAGE_LENGTH
            || pendingMessage !== null
            || uploadingMedia;
        updateMediaButtons();
    }

    function sendMessage(event) {
        event.preventDefault();
        const content = messageInput.value;
        if (!connected || !activeConversation || !content.trim()
                || content.length > MAX_MESSAGE_LENGTH || pendingMessage !== null || uploadingMedia) {
            return;
        }
        try {
            pendingMessage = content;
            pendingMessageConversationId = activeConversation.id;
            stompClient.publish({
                destination: "/app/chat.send",
                body: JSON.stringify({
                    conversationId: activeConversation.id,
                    content
                })
            });
            updateSendButton();
        } catch (error) {
            clearPendingMessage();
            showChatFeedback(localizeError(error.message), true);
            updateSendButton();
        }
    }

    function updateTyping() {
        if (!connected || !activeConversation) {
            return;
        }
        if (messageInput.value.trim() && !typingSent) {
            publishTyping(true);
            typingSent = true;
        }
        window.clearTimeout(typingTimeout);
        if (messageInput.value.trim()) {
            typingTimeout = window.setTimeout(stopTyping, 1200);
        } else {
            stopTyping();
        }
    }

    function stopTyping() {
        window.clearTimeout(typingTimeout);
        if (typingSent && connected) {
            publishTyping(false);
        }
        typingSent = false;
    }

    function publishTyping(typing) {
        if (!stompClient || !connected || !activeConversation) {
            return;
        }
        stompClient.publish({
            destination: "/app/chat.typing",
            body: JSON.stringify({ conversationId: activeConversation.id, typing })
        });
    }

    function handleTyping(body) {
        const event = parseJson(body);
        if (!event || !activeConversation || event.conversationId !== activeConversation.id
                || event.sender === `${currentUser.firstName} ${currentUser.lastName}`) {
            return;
        }
        window.clearTimeout(typingUsers.get(event.sender));
        if (!event.typing) {
            typingUsers.delete(event.sender);
        } else {
            typingUsers.set(event.sender, window.setTimeout(() => {
                typingUsers.delete(event.sender);
                renderTyping();
            }, 2500));
        }
        renderTyping();
    }

    function renderTyping() {
        const row = document.getElementById("typing-row");
        const label = document.getElementById("typing-label");
        const names = Array.from(typingUsers.keys());
        row.hidden = names.length === 0;
        if (names.length === 1) {
            label.textContent = t("typingOne", { name: names[0] });
        } else if (names.length === 2) {
            label.textContent = t("typingTwo", { first: names[0], second: names[1] });
        } else if (names.length > 2) {
            label.textContent = t("typingMany");
        } else {
            label.textContent = "";
        }
    }

    function handleUserCount(body) {
        const result = parseJson(body);
        if (result && Number.isInteger(result.count)) {
            document.getElementById("header-online-count").textContent = String(result.count);
        }
    }

    async function refreshPresence() {
        try {
            const users = await api("/api/presence");
            applyPresence(users);
        } catch (error) {
            onlineUserIds.clear();
        }
    }

    function handlePresence(body) {
        const users = parseJson(body);
        if (Array.isArray(users)) {
            applyPresence(users);
        }
    }

    function applyPresence(users) {
        onlineUserIds.clear();
        users.forEach((user) => {
            if (user && user.id) {
                onlineUserIds.add(user.id);
            }
        });
        renderConversations();
        if (typeof renderDirectContacts === "function" && directDialog.open) {
            renderDirectContacts();
        }
        if (activeConversation) {
            updateConversationHeader(activeConversation);
        }
    }

    function directConversationOther(conversation) {
        if (!conversation || conversation.type !== "DIRECT") {
            return null;
        }
        return conversation.members.find((member) => member.id !== currentUser.id) || null;
    }

    function handleServerError(body) {
        const error = parseJson(body);
        if (error && error.message) {
            clearPendingMessage();
            updateSendButton();
            showChatFeedback(localizeError(error.message), true);
        }
    }

    function parseJson(body) {
        try {
            return JSON.parse(body);
        } catch {
            showChatFeedback(t("genericError"), true);
            return null;
        }
    }

    async function openDirectDialog() {
        try {
            contacts = await api("/api/contacts");
            renderDirectContacts();
            directDialog.showModal();
        } catch (error) {
            showChatFeedback(localizeError(error.message), true);
        }
    }

    function renderDirectContacts() {
        const list = document.getElementById("direct-contact-list");
        list.replaceChildren();
        if (contacts.length === 0) {
            const empty = document.createElement("p");
            empty.className = "conversation-list-empty";
            empty.textContent = t("noContacts");
            list.append(empty);
            return;
        }
        contacts.forEach((contact) => {
            const button = contactButton(contact);
            button.addEventListener("click", async () => {
                try {
                    const conversation = await api("/api/conversations/direct", {
                        method: "POST",
                        body: JSON.stringify({ userId: contact.id })
                    });
                    directDialog.close();
                    await refreshConversations();
                    await selectConversation(conversation);
                } catch (error) {
                    showChatFeedback(localizeError(error.message), true);
                }
            });
            list.append(button);
        });
    }

    async function openGroupDialog() {
        try {
            contacts = await api("/api/contacts");
            renderGroupContacts();
            document.getElementById("group-feedback").hidden = true;
            groupDialog.showModal();
        } catch (error) {
            showChatFeedback(localizeError(error.message), true);
        }
    }

    function renderGroupContacts() {
        const list = document.getElementById("group-contact-list");
        list.replaceChildren();
        if (contacts.length === 0) {
            const empty = document.createElement("p");
            empty.className = "conversation-list-empty";
            empty.textContent = t("noContacts");
            list.append(empty);
            return;
        }

        contacts.forEach((contact) => {
            const label = document.createElement("label");
            label.className = "group-member-option";
            const checkbox = document.createElement("input");
            checkbox.type = "checkbox";
            checkbox.name = "member";
            checkbox.value = contact.id;
            const name = document.createElement("span");
            name.textContent = `${contact.firstName} ${contact.lastName}`;
            label.append(checkbox, name);
            list.append(label);
        });
    }

    function contactButton(contact) {
        const button = document.createElement("button");
        button.type = "button";
        button.className = "contact-option";
        const avatar = document.createElement("span");
        avatar.className = "small-avatar";
        avatar.textContent = initialOf(contact.firstName + contact.lastName);
        avatar.style.backgroundColor = colorFor(contact.firstName + contact.lastName);
        const name = document.createElement("strong");
        name.textContent = `${contact.firstName} ${contact.lastName}`;
        const status = document.createElement("span");
        status.className = "presence-dot";
        status.classList.toggle("is-online", onlineUserIds.has(contact.id));
        status.title = onlineUserIds.has(contact.id) ? t("online") : t("offline");
        status.setAttribute("aria-label", status.title);
        button.append(avatar, name, status);
        return button;
    }

    async function createGroup(event) {
        event.preventDefault();
        const memberIds = Array.from(
            document.querySelectorAll('#group-contact-list input[name="member"]:checked'),
            (input) => input.value);
        try {
            const conversation = await api("/api/conversations/groups", {
                method: "POST",
                body: JSON.stringify({
                    name: document.getElementById("group-name").value,
                    userIds: memberIds
                })
            });
            groupDialog.close();
            document.getElementById("group-form").reset();
            await refreshConversations();
            await selectConversation(conversation);
        } catch (error) {
            const feedback = document.getElementById("group-feedback");
            feedback.textContent = localizeError(error.message);
            feedback.classList.add("is-error");
            feedback.hidden = false;
        }
    }

    async function refreshConversations() {
        conversations = await api("/api/conversations");
        renderConversations();
        if (connected) {
            conversations
                .filter((conversation) => conversation.type !== "PUBLIC_GROUP")
                .forEach(subscribeToConversation);
        }
    }

    function showConversationInfo() {
        if (!activeConversation) {
            return;
        }
        if (activeConversation.type === "GROUP") {
            renderGroupManagement();
            groupManagementDialog.showModal();
            return;
        }
        const members = activeConversation.members.map((member) => {
            const name = `${member.firstName} ${member.lastName}`;
            return name;
        });
        showChatFeedback(`${t("memberList")}: ${members.join(", ")}`, false);
    }

    function renderGroupManagement() {
        if (!activeConversation || activeConversation.type !== "GROUP") {
            return;
        }
        const groupMemberList = document.getElementById("group-member-list");
        const isAdmin = activeConversation.members.some(
            (member) => member.id === currentUser.id && member.admin);
        groupMemberList.replaceChildren();
        activeConversation.members.forEach((member) => {
            const row = document.createElement("div");
            row.className = "group-management-row";
            const details = document.createElement("div");
            details.className = "group-management-details";
            const name = document.createElement("strong");
            name.textContent = `${member.firstName} ${member.lastName}`
                + (member.id === currentUser.id ? ` (${t("you")})` : "");
            const role = document.createElement("span");
            role.textContent = member.admin ? t("admin") : t("groupMember");
            details.append(name, role);
            row.append(details);

            if (isAdmin && member.id !== currentUser.id) {
                const actions = document.createElement("div");
                actions.className = "group-management-actions";
                const roleButton = document.createElement("button");
                roleButton.type = "button";
                roleButton.className = "text-button";
                roleButton.textContent = member.admin ? t("demoteAdmin") : t("promoteAdmin");
                roleButton.addEventListener("click", () => changeGroupRole(member.id, !member.admin));
                const removeButton = document.createElement("button");
                removeButton.type = "button";
                removeButton.className = "text-button is-danger";
                removeButton.textContent = t("removeMember");
                removeButton.addEventListener("click", () => removeGroupMember(member.id));
                actions.append(roleButton, removeButton);
                row.append(actions);
            }
            groupMemberList.append(row);
        });
        document.getElementById("leave-group-button").hidden = !activeConversation.members.some(
            (member) => member.id === currentUser.id);
        const title = document.getElementById("group-management-title");
        title.textContent = `${activeConversation.name} · ${t("members", {
            count: activeConversation.members.length
        })}`;
        document.getElementById("group-management-feedback").hidden = true;
    }

    async function changeGroupRole(userId, admin) {
        if (!activeConversation) {
            return;
        }
        try {
            const updated = await api(
                `/api/conversations/${activeConversation.id}/members/${userId}/role`,
                { method: "PATCH", body: JSON.stringify({ admin }) });
            applyGroupUpdate(updated);
            renderGroupManagement();
            showSettingsFeedback(t("groupRoleChanged"), false, "group-management-feedback");
        } catch (error) {
            showSettingsFeedback(localizeError(error.message), true, "group-management-feedback");
        }
    }

    async function removeGroupMember(userId) {
        if (!activeConversation) {
            return;
        }
        try {
            const updated = await api(
                `/api/conversations/${activeConversation.id}/members/${userId}`,
                { method: "DELETE" });
            applyGroupUpdate(updated);
            renderGroupManagement();
            showSettingsFeedback(t("groupMemberRemoved"), false, "group-management-feedback");
        } catch (error) {
            showSettingsFeedback(localizeError(error.message), true, "group-management-feedback");
        }
    }

    async function leaveCurrentGroup() {
        if (!activeConversation || activeConversation.type !== "GROUP") {
            return;
        }
        try {
            const updated = await api(`/api/conversations/${activeConversation.id}/leave`, {
                method: "POST"
            });
            conversations = conversations.filter((item) => item.id !== updated.id);
            groupManagementDialog.close();
            activeConversation = null;
            activeConversationPanel.hidden = true;
            emptyConversation.hidden = false;
            chatLayout.classList.remove("is-conversation-open");
            chatApp.classList.remove("in-conversation");
            document.getElementById("mobile-back").hidden = true;
            messageInput.value = "";
            updateSendButton();
            renderConversations();
            showChatFeedback(t("leftGroup"), false);
        } catch (error) {
            showSettingsFeedback(localizeError(error.message), true, "group-management-feedback");
        }
    }

    function applyGroupUpdate(updated) {
        const index = conversations.findIndex((item) => item.id === updated.id);
        if (index < 0) {
            conversations.unshift(updated);
        } else {
            conversations[index] = updated;
        }
        if (activeConversation?.id === updated.id) {
            activeConversation = updated;
            updateConversationHeader(updated);
        }
        renderConversations();
    }

    function openForwardDialog(message) {
        if (!connected) {
            showChatFeedback(t("onlineRequired"), true);
            return;
        }
        messageToForward = message;
        const list = document.getElementById("forward-conversation-list");
        list.replaceChildren();
        const targets = conversations.filter((conversation) =>
            conversation.id !== message.conversationId);
        targets.forEach((conversation) => {
            const label = document.createElement("label");
            label.className = "group-member-option";
            const checkbox = document.createElement("input");
            checkbox.type = "checkbox";
            checkbox.name = "conversation";
            checkbox.value = conversation.id;
            checkbox.addEventListener("change", () => {
                const checked = list.querySelectorAll('input[name="conversation"]:checked').length;
                const feedback = document.getElementById("forward-feedback");
                if (checked > 10) {
                    checkbox.checked = false;
                    showSettingsFeedback(t("forwardLimit"), true, "forward-feedback");
                } else {
                    feedback.hidden = true;
                }
            });
            const title = document.createElement("span");
            title.textContent = conversationTitle(conversation);
            label.append(checkbox, title);
            list.append(label);
        });
        const feedback = document.getElementById("forward-feedback");
        feedback.hidden = true;
        feedback.textContent = "";
        forwardDialog.showModal();
    }

    async function forwardSelectedMessage(event) {
        event.preventDefault();
        if (!connected || !messageToForward) {
            showChatFeedback(t("onlineRequired"), true);
            return;
        }
        const conversationIds = Array.from(
            document.querySelectorAll('#forward-conversation-list input[name="conversation"]:checked'),
            (input) => input.value);
        const feedback = document.getElementById("forward-feedback");
        if (!conversationIds.length) {
            showSettingsFeedback(t("selectForwardConversations"), true, "forward-feedback");
            return;
        }
        if (conversationIds.length > 10) {
            showSettingsFeedback(t("forwardLimit"), true, "forward-feedback");
            return;
        }
        try {
            const sentMessages = await api(`/api/messages/${messageToForward.id}/forward`, {
                method: "POST",
                body: JSON.stringify({ conversationIds })
            });
            sentMessages.forEach((message) => handleIncoming(JSON.stringify(message)));
            forwardDialog.close();
            messageToForward = null;
            showChatFeedback(t("forwardSent"), false);
        } catch (error) {
            feedback.textContent = localizeError(error.message);
            feedback.classList.add("is-error");
            feedback.hidden = false;
        }
    }

    async function openAddMembersDialog() {
        if (!activeConversation || activeConversation.type !== "GROUP") {
            return;
        }
        try {
            contacts = await api("/api/contacts");
        } catch (error) {
            showChatFeedback(localizeError(error.message), true);
            return;
        }
        const currentMemberIds = new Set(activeConversation.members.map((member) => member.id));
        const availableContacts = contacts.filter((contact) => !currentMemberIds.has(contact.id));
        const list = document.getElementById("add-members-contact-list");
        list.replaceChildren();
        if (availableContacts.length === 0) {
            const empty = document.createElement("p");
            empty.className = "conversation-list-empty";
            empty.textContent = t("noContacts");
            list.append(empty);
        } else {
            availableContacts.forEach((contact) => {
                const label = document.createElement("label");
                label.className = "group-member-option";
                const checkbox = document.createElement("input");
                checkbox.type = "checkbox";
                checkbox.name = "member";
                checkbox.value = contact.id;
                const name = document.createElement("span");
                name.textContent = `${contact.firstName} ${contact.lastName}`;
                label.append(checkbox, name);
                list.append(label);
            });
        }
        const feedback = document.getElementById("add-members-feedback");
        feedback.hidden = true;
        feedback.textContent = "";
        addMembersDialog.showModal();
    }

    async function addGroupMembers(event) {
        event.preventDefault();
        if (!activeConversation || activeConversation.type !== "GROUP") {
            return;
        }
        const userIds = Array.from(
            document.querySelectorAll('#add-members-contact-list input[name="member"]:checked'),
            (input) => input.value);
        const feedback = document.getElementById("add-members-feedback");
        if (userIds.length === 0) {
            feedback.textContent = t("selectMembers");
            feedback.classList.add("is-error");
            feedback.hidden = false;
            return;
        }
        const conversationId = activeConversation.id;
        try {
            const updated = await api(`/api/conversations/${conversationId}/members`, {
                method: "POST",
                body: JSON.stringify({ userIds })
            });
            conversations = conversations.map((item) => item.id === updated.id ? updated : item);
            activeConversation = updated;
            renderConversations();
            updateConversationHeader(updated);
            addMembersDialog.close();
            showChatFeedback(t("groupMembersAdded", { group: updated.name }), false);
        } catch (error) {
            feedback.textContent = localizeError(error.message);
            feedback.classList.add("is-error");
            feedback.hidden = false;
        }
    }

    function handleConversationUpdate(body) {
        const updated = parseJson(body);
        if (!updated || updated.type !== "GROUP" || !Array.isArray(updated.members)) {
            return;
        }
        const existingIndex = conversations.findIndex((item) => item.id === updated.id);
        const ownMembership = updated.members.find((member) => member.id === currentUser.id);
        if (!ownMembership) {
            if (existingIndex < 0) {
                return;
            }
            conversations.splice(existingIndex, 1);
            if (activeConversation?.id === updated.id) {
                stopTyping();
                activeConversation = null;
                activeConversationPanel.hidden = true;
                emptyConversation.hidden = false;
                chatLayout.classList.remove("is-conversation-open");
                chatApp.classList.remove("in-conversation");
                document.getElementById("mobile-back").hidden = true;
                messageInput.value = "";
                typingUsers.forEach((timeout) => window.clearTimeout(timeout));
                typingUsers.clear();
                renderTyping();
            }
            if (groupManagementDialog.open) {
                groupManagementDialog.close();
            }
            renderConversations();
            showChatFeedback(t("memberRemoved", { group: updated.name }), false);
            return;
        }
        if (existingIndex < 0) {
            conversations.unshift(updated);
            subscribeToConversation(updated);
        } else {
            conversations[existingIndex] = updated;
        }
        renderConversations();
        if (activeConversation?.id === updated.id) {
            activeConversation = updated;
            updateConversationHeader(updated);
            if (groupManagementDialog.open) {
                renderGroupManagement();
            }
        }
        if (existingIndex < 0) {
            showChatFeedback(t("addedToGroup", {
                group: updated.name,
                name: ownMembership.addedByName || t("unknownInviter")
            }), false);
        }
    }

    async function signOut() {
        stopVoiceRecording(false);
        try {
            if (stompClient) {
                await stompClient.deactivate();
                stompClient = null;
            }
            await api("/api/auth/logout", { method: "POST" });
            clearAuthForms();
            window.location.reload();
        } catch (error) {
            showChatFeedback(localizeError(error.message), true);
        }
    }

    function closeMobileConversation() {
        chatLayout.classList.remove("is-conversation-open");
        chatApp.classList.remove("in-conversation");
        document.getElementById("mobile-back").hidden = true;
    }

    function updateConnectionStatus(isConnected) {
        connected = isConnected;
        chatApp.classList.toggle("is-offline", !isConnected);
        setConnectionLabel(isConnected ? "Online" : t("reconnecting"),
            isConnected ? "online" : "reconnecting");
        [
            "add-direct-button",
            "create-group-button",
            "empty-new-direct",
            "profile-button",
            "account-details-button",
            "conversation-info-button",
            "conversation-add-members-button",
            "new-messages-button"
        ].forEach((id) => {
            const button = document.getElementById(id);
            if (button) {
                button.disabled = !isConnected;
            }
        });
        document.querySelectorAll(".filter-button").forEach((button) => {
            button.disabled = !isConnected;
        });
        if (!isConnected) {
            document.querySelectorAll("dialog[open]").forEach((dialog) => dialog.close());
        }
        messageInput.disabled = !isConnected || !activeConversation;
        emojiToggle.disabled = !isConnected || !activeConversation;
        updateSendButton();
    }

    function setConnectionLabel(text, state) {
        const banner = document.getElementById("connection-banner");
        const label = document.getElementById("connection-label");
        label.textContent = state === "online" ? t("connectionOnline") : text;
        banner.classList.remove("is-online", "is-reconnecting");
        if (state === "online") {
            banner.classList.add("is-online");
        } else if (state === "reconnecting") {
            banner.classList.add("is-reconnecting");
        }
    }

    function showAuthFeedback(message, isError = false) {
        authFeedback.textContent = message;
        authFeedback.classList.toggle("is-error", isError);
        authFeedback.hidden = false;
    }

    function clearAuthFeedback() {
        authFeedback.textContent = "";
        authFeedback.hidden = true;
        authFeedback.classList.remove("is-error");
    }

    function showChatFeedback(message, isError = false) {
        chatFeedback.textContent = message;
        chatFeedback.classList.toggle("is-error", isError);
        chatFeedback.hidden = false;
    }

    function clearChatFeedback() {
        chatFeedback.textContent = "";
        chatFeedback.hidden = true;
        chatFeedback.classList.remove("is-error");
    }

    function localizeError(message) {
        if (language === "en") {
            if (message.includes("SMTP is not configured")
                    || message.includes("SMTP credentials are missing")
                    || message.includes("mail service is unavailable")
                    || message.includes("The email could not be sent")) return t("emailSendFailure");
            if (message.includes("If a verified account exists")) return t("passwordResetRequested");
            if (message.includes("Password changed")) return t("passwordResetSuccess");
            if (message.includes("Password reset link")) return t("invalidResetLink");
            return message;
        }
        if (message.includes("Email or password")) return t("invalidLogin");
        if (message.includes("Verify your email")) return t("verifyBeforeLogin");
        if (message.includes("Passwords do not match")) return t("passwordMismatch");
        if (message.includes("72 UTF-8 bytes")) return t("passwordTooLong");
        if (message.includes("Current password is incorrect")) return t("currentPasswordIncorrect");
        if (message.includes("different from your current password")) return t("passwordMustDiffer");
        if (message.includes("Images must be JPEG or PNG")
                || message.includes("Only JPEG/PNG images")
                || message.includes("Share a JPEG/PNG image")
                || message.includes("uploaded document is invalid")) return t("invalidMediaType");
        if (message.includes("Voice notes must use a supported audio format")) return t("invalidMediaType");
        if (message.includes("Connect to chat")) return t("onlineRequired");
        if (message.includes("uploaded file exceeds the server size limit")
                || message.includes("uploaded file is too large")) return t("uploadTooLarge");
        if (message.includes("required fields")) return t("requiredFields");
        if (message.includes("already exists")) return t("accountExists");
        if (message.includes("Verification link")) return t("invalidVerification");
        if (message.includes("Password reset link")) return t("invalidResetLink");
        if (message.includes("SMTP") || message.includes("email could not be sent")) return t("emailSendFailure");
        if (message.includes("Messages must")) return t("messageTooLong");
        if (message.includes("message could not be sent")) return t("sendFailed");
        if (message.includes("Group name must")) return t("groupNameInvalid");
        if (message.includes("group can have at most")) return t("groupLimit");
        if (message.includes("Members can only be added")) return t("groupOnlyMembers");
        if (message.includes("selected accounts are unavailable")) return t("accountUnavailable");
        if (message.includes("account was not found")) return t("accountNotFound");
        if (message.includes("not a member of this conversation")) return t("notConversationMember");
        if (message.includes("Conversation not found")) return t("conversationNotFound");
        if (message.includes("Please sign in again")) return t("signInAgain");
        if (message.includes("Check your email")) return t("registrationSuccess");
        if (message.includes("If an unverified")) return t("resendSuccess");
        if (message.includes("If a verified account exists")) return t("passwordResetRequested");
        if (message.includes("Password changed")) return t("passwordResetSuccess");
        return message || t("genericError");
    }

    function initialOf(name) {
        return Array.from(name.trim())[0]?.toLocaleUpperCase() || "?";
    }

    function colorFor(value) {
        let hash = 0;
        for (const character of value) {
            hash = ((hash << 5) - hash + character.codePointAt(0)) | 0;
        }
        return `hsl(${Math.abs(hash) % 360} 48% 39%)`;
    }

    function formatTime(timestamp) {
        const date = new Date(timestamp);
        if (Number.isNaN(date.getTime())) {
            return "";
        }
        return new Intl.DateTimeFormat(language === "sw" ? "sw-TZ" : "en", {
            hour: "numeric",
            minute: "2-digit"
        }).format(date);
    }

    function messageDateKey(timestamp) {
        const date = new Date(timestamp);
        if (Number.isNaN(date.getTime())) {
            return "";
        }
        return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}`
            + `-${String(date.getDate()).padStart(2, "0")}`;
    }

    function formatMessageDate(timestamp) {
        const date = new Date(timestamp);
        if (Number.isNaN(date.getTime())) {
            return "";
        }
        const today = new Date();
        const yesterday = new Date(today);
        yesterday.setDate(yesterday.getDate() - 1);
        if (messageDateKey(date) === messageDateKey(today)) {
            return t("today");
        }
        if (messageDateKey(date) === messageDateKey(yesterday)) {
            return t("yesterday");
        }
        return new Intl.DateTimeFormat(language === "sw" ? "sw-TZ" : "en", {
            weekday: "long",
            year: "numeric",
            month: "long",
            day: "numeric"
        }).format(date);
    }

    class ApiError extends Error {
        constructor(message, status) {
            super(message);
            this.status = status;
        }
    }
})();
