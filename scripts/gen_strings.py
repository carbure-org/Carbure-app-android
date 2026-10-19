"""Generates values/strings.xml (English) and values-fr/strings.xml (French) from one table."""
from pathlib import Path
from xml.sax.saxutils import escape

S = [
    # App
    ("app_name", "Carbure", "Carbure"),
    ("notification_channel_name", "Notifications", "Notifications"),
    ("slogan", "Take back control of your budget", "Reprenez le contrôle de votre budget"),
    # Generic
    ("ok", "OK", "OK"),
    ("cancel", "Cancel", "Annuler"),
    ("apply", "Apply", "Appliquer"),
    ("retry", "Retry", "Réessayer"),
    ("back", "Back", "Retour"),
    ("close", "Close", "Fermer"),
    ("menu", "Menu", "Menu"),
    ("on", "On", "Activé"),
    ("off", "Off", "Désactivé"),
    ("refresh", "Refresh", "Actualiser"),
    ("no_data", "No data available", "Aucune donnée disponible"),
    # Login
    ("login_welcome", "Welcome", "Bienvenue"),
    ("login_subtitle", "Sign in to access your finances", "Connectez-vous pour accéder à vos finances"),
    ("login_username", "Username", "Nom d'utilisateur"),
    ("login_username_placeholder", "Enter your username", "Entrez votre nom d'utilisateur"),
    ("login_password", "Password", "Mot de passe"),
    ("login_password_placeholder", "Enter your password", "Entrez votre mot de passe"),
    ("login_sign_in", "Sign In", "Se connecter"),
    ("login_signing_in", "Signing in...", "Connexion..."),
    ("login_or_use", "or use", "ou utiliser"),
    ("server_url", "Server URL", "URL du serveur"),
    ("server_settings", "Server settings", "Réglages du serveur"),
    ("server_url_placeholder", "https://api.example.com/", "https://api.example.com/"),
    ("server_test", "Test", "Tester"),
    ("server_testing", "Testing...", "Test en cours..."),
    ("server_reachable", "Server reachable", "Serveur joignable"),
    ("server_reachable_version", "Server reachable (version %1$s)", "Serveur joignable (version %1$s)"),
    ("server_unreachable", "Unable to reach the server. Please check the URL", "Impossible de joindre le serveur. Vérifiez l'URL"),
    ("biometrics", "Biometrics", "Biométrie"),
    ("biometric_prompt_reason", "Authenticate to access Carbure", "Authentifiez-vous pour accéder à Carbure"),
    # Errors
    ("error_fill_fields", "Please fill in all fields correctly", "Veuillez remplir correctement tous les champs"),
    ("error_invalid_credentials", "Invalid username or password", "Nom d'utilisateur ou mot de passe incorrect"),
    ("error_mfa_invalid_code", "Invalid code. Please try again", "Code invalide. Veuillez réessayer"),
    ("error_mfa_expired", "The login has expired. Please sign in again", "La connexion a expiré. Veuillez vous reconnecter"),
    ("error_account_locked", "Account locked after too many failed attempts. Ask an administrator to unlock it", "Compte bloqué après trop d'échecs. Demandez à un administrateur de le débloquer"),
    ("error_update_required", "This server needs a newer version of Carbure. Please update the app", "Ce serveur nécessite une version plus récente de Carbure. Veuillez mettre à jour l'application"),
    # Appearance
    ("appearance", "Appearance", "Apparence"),
    ("appearance_description", "System follows the appearance of your device. The theme is saved in your profile and shared with the web portal.", "Système suit l'apparence de votre appareil. Le thème est enregistré dans votre profil et partagé avec le portail web."),
    ("theme_system", "System", "Système"),
    ("theme_light", "Light", "Clair"),
    ("theme_dark", "Dark", "Sombre"),
    ("theme_save_migration_pending", "The theme is kept on this device: the server must apply its database migrations to save it.", "Le thème est conservé sur cet appareil : le serveur doit appliquer ses migrations de base de données pour l'enregistrer."),
    ("theme_save_failed", "The theme is kept on this device but could not be saved on the server.", "Le thème est conservé sur cet appareil mais n'a pas pu être enregistré sur le serveur."),
    # Server links
    ("server_link_title", "Connect to this server?", "Se connecter à ce serveur ?"),
    ("server_link_message", "The link opens Carbure on %1$s. Only continue if it is your server: your password will be sent to it.", "Le lien ouvre Carbure sur %1$s. Ne continuez que s'il s'agit de votre serveur : votre mot de passe lui sera envoyé."),
    ("server_link_sign_out", "You will be signed out of the current server.", "Vous serez déconnecté du serveur actuel."),
    ("server_link_use", "Use this server", "Utiliser ce serveur"),
    # Two-factor login
    ("mfa_title", "Two-factor authentication", "Double authentification"),
    ("mfa_code_prompt", "Enter the code shown by your authenticator app.", "Saisissez le code affiché par votre application d'authentification."),
    ("mfa_enroll_message", "Your server requires two-factor authentication. Add this key to your authenticator app, then enter the code it shows.", "Votre serveur impose la double authentification. Ajoutez cette clé à votre application d'authentification, puis saisissez le code qu'elle affiche."),
    ("mfa_open_authenticator", "Add to an authenticator app", "Ajouter à une application d'authentification"),
    ("mfa_copy_key", "Copy the key", "Copier la clé"),
    ("mfa_code", "Code or recovery code", "Code ou code de secours"),
    ("mfa_verify", "Verify", "Vérifier"),
    ("mfa_recovery_title", "Recovery codes", "Codes de secours"),
    ("mfa_recovery_message", "Keep these codes in a safe place. Each one lets you sign in once if you lose your phone. They will not be shown again.", "Conservez ces codes en lieu sûr. Chacun permet de vous connecter une fois si vous perdez votre téléphone. Ils ne seront plus affichés."),
    ("mfa_copy_codes", "Copy the codes", "Copier les codes"),
    ("mfa_recovery_done", "I have kept them", "Je les ai conservés"),
    ("error_server_not_found", "Server not found. Please check the URL", "Serveur introuvable. Veuillez vérifier l'URL"),
    ("error_server", "Server error. Please try again later", "Erreur serveur. Veuillez réessayer plus tard"),
    ("error_server_code", "Server error (code %1$d)", "Erreur serveur (code %1$d)"),
    ("error_connection", "Connection error. Please try again", "Erreur de connexion. Veuillez réessayer"),
    ("error_unable_to_connect", "Unable to connect to server. Please check the URL and your connection", "Impossible de se connecter au serveur. Vérifiez l'URL et votre connexion"),
    ("error_invalid_server_url", "Invalid server URL.", "URL du serveur invalide."),
    ("error_invalid_response", "Invalid response from server.", "Réponse invalide du serveur."),
    ("error_not_authenticated", "Not authenticated. Please log in again.", "Non authentifié. Veuillez vous reconnecter."),
    ("error_biometric_login_unavailable", "Biometric login is not available", "La connexion biométrique n'est pas disponible"),
    ("error_credentials_other_server", "The saved credentials belong to another server. Please login with password.", "Les identifiants enregistrés appartiennent à un autre serveur. Connectez-vous avec votre mot de passe."),
    ("server_change_title", "Change server?", "Changer de serveur ?"),
    ("server_change_message", "You will be signed out and the saved password will be forgotten. Your username and password will then be sent to %1$s.", "Vous serez déconnecté et le mot de passe enregistré sera oublié. Votre identifiant et votre mot de passe seront ensuite envoyés à %1$s."),
    ("server_change_confirm", "Change server", "Changer de serveur"),
    ("error_no_saved_credentials", "No saved credentials found. Please login with password.", "Aucun identifiant enregistré. Veuillez vous connecter avec votre mot de passe."),
    ("error_biometric_not_available", "Biometric authentication is not available on this device", "L'authentification biométrique n'est pas disponible sur cet appareil"),
    ("error_biometric_not_enrolled", "No biometric data is enrolled. Please set up a fingerprint or face unlock in Settings", "Aucune donnée biométrique n'est enregistrée. Veuillez configurer l'empreinte ou le visage dans les Paramètres"),
    ("error_biometric_failed", "Biometric authentication failed", "L'authentification biométrique a échoué"),
    # Splash
    ("loading_categories", "Loading categories", "Chargement des catégories"),
    ("loading_budgets", "Loading budgets", "Chargement des budgets"),
    ("loading_transactions", "Loading transactions", "Chargement des transactions"),
    ("loading_insights", "Loading insights", "Chargement des analyses"),
    ("loading_data", "Loading data", "Chargement des données"),
    ("loading_progress_format", "Loading progress: %1$d%%", "Progression : %1$d%%"),
    ("load_failed", "Unable to load your data", "Impossible de charger vos données"),
    ("version_format", "Version v%1$s", "Version v%1$s"),
    ("build_format", "Build %1$s", "Build %1$s"),
    ("credits", "Made with ❤️ by Ludo & Sterenn", "Fait avec ❤️ par Ludo & Sterenn"),
    # Main
    ("previous_month", "Previous month", "Mois précédent"),
    ("next_month", "Next month", "Mois suivant"),
    ("filter_pointed", "Filter pointed transactions", "Filtrer les transactions pointées"),
    ("transactions_tab_format", "%1$d Transactions", "%1$d Transactions"),
    ("budget", "Budget", "Budget"),
    ("insights", "Insights", "Aperçus"),
    # Transactions
    ("transaction_list", "Transaction list", "Liste des transactions"),
    ("no_transactions", "No transactions", "Aucune transaction"),
    ("transaction_accessibility_format", "%1$s, %2$s, %3$s", "%1$s, %2$s, %3$s"),
    ("transaction_already_pointed", "Transaction already pointed", "Transaction déjà pointée"),
    ("tap_to_view_details", "Tap to view details", "Appuyez pour voir les détails"),
    ("description", "Description", "Description"),
    ("date", "Date", "Date"),
    ("card", "Card", "Carte"),
    ("categorize", "Categorize", "Catégoriser"),
    ("point", "Point", "Pointer"),
    ("category_format", "Category: %1$s", "Catégorie : %1$s"),
    ("amount_format", "Amount: %1$s", "Montant : %1$s"),
    # Categories
    ("select_category", "Select a category", "Sélectionnez une catégorie"),
    ("no_categories", "No categories", "Aucune catégorie"),
    ("shows_subcategories", "Shows subcategories", "Affiche les sous-catégories"),
    ("selects_category", "Selects this category", "Sélectionne cette catégorie"),
    # Budgets
    ("select_budget_line", "Select a budget line", "Sélectionnez une ligne de budget"),
    ("consumed", "Consumed", "Consommé"),
    ("budget_accessibility_with_budget", "%1$s, %2$s euros spent of %3$s euros, %4$s percent used", "%1$s, %2$s euros dépensés sur %3$s euros, %4$s pour cent utilisés"),
    ("budget_accessibility_without_budget", "%1$s, %2$s euros spent, no budget set", "%1$s, %2$s euros dépensés, aucun budget défini"),
    ("budget_editor_for", "Budget editor for %1$s", "Éditeur de budget pour %1$s"),
    ("edit_budget", "Edit budget", "Modifier le budget"),
    ("edit_budget_title", "Edit Budget", "Modifier le budget"),
    ("current_format", "Current: %1$s", "Actuel : %1$s"),
    ("budget_amount", "Budget amount", "Montant du budget"),
    ("invalid_whole_number", "Please enter a valid whole number", "Veuillez entrer un nombre entier valide"),
    ("hide_budget_graph", "Hide budget graph", "Masquer le graphique"),
    ("show_budget_graph", "Show budget graph", "Afficher le graphique"),
    # Insights
    ("square_legend", "1 square = %1$s", "1 carré = %1$s"),
    ("credit_chart", "Credit breakdown chart", "Graphique de répartition des crédits"),
    ("credit_chart_value", "%1$s spent, %2$s planned, %3$s earned", "%1$s dépensés, %2$s planifiés, %3$s perçus"),
    # Menu
    ("trend", "Trend", "Tendance"),
    ("sync", "Sync", "Synchronisation"),
    ("settings", "Settings", "Paramètres"),
    ("about", "About", "À propos"),
    ("logout", "Logout", "Déconnexion"),
    # Trend
    ("last_months_format", "Last %1$d months", "%1$d derniers mois"),
    ("income", "Income", "Revenus"),
    ("spending", "Spending", "Dépenses"),
    ("balance", "Balance", "Solde"),
    ("set_aside", "Set aside", "Mis de côté"),
    ("overspent", "Overspent", "Dépassement"),
    ("history_loading", "Loading your history...", "Chargement de votre historique..."),
    ("history_load_failed", "Unable to load your history", "Impossible de charger votre historique"),
    ("average_spending", "Average spending", "Dépense moyenne"),
    ("average_income", "Average income", "Revenu moyen"),
    ("cumulated_balance", "Cumulated balance", "Solde cumulé"),
    ("months_over_budget", "Months over budget", "Mois hors budget"),
    ("highest_month", "Highest month", "Mois le plus élevé"),
    ("lowest_month", "Lowest month", "Mois le plus bas"),
    ("count_of_total", "%1$d of %2$d", "%1$d sur %2$d"),
    ("spending_up_format", "Spending up by %1$s per month", "Dépenses en hausse de %1$s par mois"),
    ("spending_down_format", "Spending down by %1$s per month", "Dépenses en baisse de %1$s par mois"),
    ("spending_stable", "Spending is stable", "Dépenses stables"),
    # Bank sync
    ("bank_sync", "Bank Sync", "Synchronisation bancaire"),
    ("console", "Console", "Console"),
    ("start_sync", "Start Sync", "Démarrer la synchronisation"),
    ("syncing", "Syncing...", "Synchronisation..."),
    ("sync_ready", "Ready", "Prêt"),
    ("sync_completed", "Sync completed", "Synchronisation terminée"),
    ("sync_failed", "Sync failed", "Synchronisation échouée"),
    ("sync_waiting", "Press Start to synchronize with your bank", "Appuyez sur Démarrer pour synchroniser avec votre banque"),
    ("sync_log_starting", "Starting bank synchronization...", "Démarrage de la synchronisation bancaire..."),
    ("sync_log_connecting", "Connecting to bank service...", "Connexion au service bancaire..."),
    ("sync_log_connected", "Connected. Receiving data...", "Connecté. Réception des données..."),
    ("sync_log_completed", "Synchronization completed successfully!", "Synchronisation terminée avec succès !"),
    ("sync_log_failed", "Synchronization failed: %1$s", "Échec de la synchronisation : %1$s"),
    ("sync_log_cancelled", "Synchronization cancelled", "Synchronisation annulée"),
    # Settings
    ("server_configuration", "Server Configuration", "Configuration du serveur"),
    ("server_description", "Enter the URL of your Carbure API server.", "Entrez l'URL de votre serveur API Carbure."),
    ("invalid_url", "Please enter a valid URL", "Veuillez entrer une URL valide"),
    ("save_changes", "Save Changes", "Enregistrer"),
    ("current_server", "Current Server", "Serveur actuel"),
    ("settings_saved", "Settings saved", "Paramètres enregistrés"),
    ("reset_to_default", "Reset to Default", "Réinitialiser par défaut"),
    ("reset_description", "Restore the default server URL", "Restaurer l'URL du serveur par défaut"),
    ("security", "Security", "Sécurité"),
    ("biometric_auth", "Biometric Authentication", "Authentification biométrique"),
    ("biometric_description", "Use your fingerprint or face to quickly sign in to Carbure", "Utilisez votre empreinte ou votre visage pour vous connecter rapidement à Carbure"),
    ("biometric_not_available", "Biometric authentication is not available on this device", "L'authentification biométrique n'est pas disponible sur cet appareil"),
    ("notifications", "Notifications", "Notifications"),
    ("test_push", "Test Push Notification", "Tester les notifications Push"),
    ("test_push_description", "Send a test notification to this device", "Envoyer une notification de test à cet appareil"),
    ("sending", "Sending...", "Envoi en cours..."),
    ("push_sent", "Notification sent!", "Notification envoyée !"),
    ("push_failed", "Failed to send notification", "Échec de l'envoi de la notification"),
    ("push_no_device", "No device is registered for the notifications. Sign in again with notifications allowed", "Aucun appareil n'est enregistré pour les notifications. Reconnectez-vous en autorisant les notifications"),
    ("push_refused", "The notification was not sent: %1$s", "La notification n'a pas été envoyée : %1$s"),
    ("push_not_available", "Push notifications not available", "Notifications Push non disponibles"),
    ("push_not_available_description", "Enable notifications in Settings to test push", "Activez les notifications dans Paramètres pour tester"),
    # About / Logout
    ("copyright", "© 2023-2026 All rights reserved", "© 2023-2026 Tous droits réservés"),
    ("logout_message", "Are you sure you want to logout?", "Êtes-vous sûr de vouloir vous déconnecter ?"),
    ("logout_description", "You will need to log in again to access your data.", "Vous devrez vous reconnecter pour accéder à vos données."),
    ("log_out", "Log out", "Se déconnecter"),
    # Demo mode
    ("demo_try", "Try the demo", "Essayer la démo"),
    ("demo_try_description", "Explore Carbure with sample data on the demo server", "Découvrez Carbure avec des données d'exemple sur le serveur de démo"),
    ("error_demo_unavailable", "The demo server is not available. Please try again later", "Le serveur de démo n'est pas disponible. Veuillez réessayer plus tard"),
    ("demo_badge", "DEMO", "DÉMO"),
]

NON_TRANSLATABLE = [("notification_channel_id", "carbure_default")]


def android_escape(value: str) -> str:
    value = escape(value.replace("...", "…")).replace("'", "\\'").replace('"', '\\"')
    return "\\" + value if value.startswith(("@", "?")) else value


def write(path: Path, column: int, extra: list) -> None:
    lines = ['<?xml version="1.0" encoding="utf-8"?>', "<resources>"]
    for key, value in extra:
        lines.append(f'    <string name="{key}" translatable="false">{android_escape(value)}</string>')
    for row in S:
        lines.append(f'    <string name="{row[0]}">{android_escape(row[column])}</string>')
    lines.append("</resources>")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")


res = Path(__file__).resolve().parent.parent / "app/src/main/res"
keys = [row[0] for row in S]
assert len(keys) == len(set(keys)), "duplicate keys"
write(res / "values/strings.xml", 1, NON_TRANSLATABLE)
write(res / "values-fr/strings.xml", 2, [])
print(f"{len(S)} strings written")
