# Keep names and entries of enums persisted as strings in DataStore (SettingsRepository)
# so saved preferences remain stable across debug and minified release builds.
-keep enum dev.standby.domain.model.ClockStyle { *; }
-keep enum dev.standby.domain.model.ThemeOption { *; }
-keep enum dev.standby.domain.model.TimeFormat { *; }
-keep enum dev.standby.domain.model.ScreenOffDelay { *; }
-keep enum dev.standby.domain.model.TemperatureUnit { *; }
-keep enum dev.standby.domain.model.WidgetType { *; }
