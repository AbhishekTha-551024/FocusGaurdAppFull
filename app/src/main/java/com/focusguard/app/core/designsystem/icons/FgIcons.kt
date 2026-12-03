package com.focusguard.app.core.designsystem.icons

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.focusguard.app.R

/**
 * Original 24dp vector icon registry for FocusGuard (unified 1.9dp rounded stroke +
 * subtle duotone focal fills).
 */
object FgIcons {
    @DrawableRes val Home = R.drawable.fg_ic_home
    @DrawableRes val Block = R.drawable.fg_ic_block
    @DrawableRes val Hourglass = R.drawable.fg_ic_hourglass
    @DrawableRes val Settings = R.drawable.fg_ic_settings
    @DrawableRes val ArrowBack = R.drawable.fg_ic_arrow_back
    @DrawableRes val ArrowForward = R.drawable.fg_ic_arrow_forward
    @DrawableRes val ChevronRight = R.drawable.fg_ic_chevron_right
    @DrawableRes val ChevronDown = R.drawable.fg_ic_chevron_down
    @DrawableRes val ChevronUp = R.drawable.fg_ic_chevron_up
    @DrawableRes val Close = R.drawable.fg_ic_close
    @DrawableRes val Check = R.drawable.fg_ic_check
    @DrawableRes val CheckCircle = R.drawable.fg_ic_check_circle
    @DrawableRes val Add = R.drawable.fg_ic_add
    @DrawableRes val Remove = R.drawable.fg_ic_remove
    @DrawableRes val Delete = R.drawable.fg_ic_delete
    @DrawableRes val Edit = R.drawable.fg_ic_edit
    @DrawableRes val Search = R.drawable.fg_ic_search
    @DrawableRes val Lock = R.drawable.fg_ic_lock
    @DrawableRes val LockOpen = R.drawable.fg_ic_lock_open
    @DrawableRes val LockClock = R.drawable.fg_ic_lock_clock
    @DrawableRes val Shield = R.drawable.fg_ic_shield
    @DrawableRes val Security = R.drawable.fg_ic_security
    @DrawableRes val VerifiedUser = R.drawable.fg_ic_verified_user
    @DrawableRes val Admin = R.drawable.fg_ic_admin
    @DrawableRes val Key = R.drawable.fg_ic_key
    @DrawableRes val Accessibility = R.drawable.fg_ic_accessibility
    @DrawableRes val Account = R.drawable.fg_ic_account
    @DrawableRes val People = R.drawable.fg_ic_people
    @DrawableRes val Supervisor = R.drawable.fg_ic_supervisor
    @DrawableRes val Phone = R.drawable.fg_ic_phone
    @DrawableRes val Device = R.drawable.fg_ic_device
    @DrawableRes val BatteryAlert = R.drawable.fg_ic_battery_alert
    @DrawableRes val BatteryCharging = R.drawable.fg_ic_battery_charging
    @DrawableRes val BatterySaver = R.drawable.fg_ic_battery_saver
    @DrawableRes val Notifications = R.drawable.fg_ic_notifications
    @DrawableRes val Info = R.drawable.fg_ic_info
    @DrawableRes val Warning = R.drawable.fg_ic_warning
    @DrawableRes val Privacy = R.drawable.fg_ic_privacy
    @DrawableRes val Timer = R.drawable.fg_ic_timer
    @DrawableRes val Schedule = R.drawable.fg_ic_schedule
    @DrawableRes val PlayCircle = R.drawable.fg_ic_play_circle
    @DrawableRes val SoundWave = R.drawable.fg_ic_sound_wave
    @DrawableRes val Vibration = R.drawable.fg_ic_vibration
    @DrawableRes val Mindful = R.drawable.fg_ic_mindful
    @DrawableRes val Heart = R.drawable.fg_ic_heart
    @DrawableRes val Bookmark = R.drawable.fg_ic_bookmark
    @DrawableRes val BookmarkFilled = R.drawable.fg_ic_bookmark_filled
    @DrawableRes val Image = R.drawable.fg_ic_image
    @DrawableRes val Wallpaper = R.drawable.fg_ic_wallpaper
    @DrawableRes val Layers = R.drawable.fg_ic_layers
    @DrawableRes val Language = R.drawable.fg_ic_language
    @DrawableRes val Email = R.drawable.fg_ic_email
    @DrawableRes val Launch = R.drawable.fg_ic_launch
    @DrawableRes val Exit = R.drawable.fg_ic_exit
    @DrawableRes val CloudDone = R.drawable.fg_ic_cloud_done
    @DrawableRes val Rocket = R.drawable.fg_ic_rocket
    @DrawableRes val Touch = R.drawable.fg_ic_touch
    @DrawableRes val Visibility = R.drawable.fg_ic_visibility
    @DrawableRes val VisibilityOff = R.drawable.fg_ic_visibility_off
    @DrawableRes val Android = R.drawable.fg_ic_android
    @DrawableRes val Power = R.drawable.fg_ic_power
    @DrawableRes val Notice = R.drawable.fg_ic_notice
    @DrawableRes val Help = R.drawable.fg_ic_help
    @DrawableRes val Copyright = R.drawable.fg_ic_copyright
    @DrawableRes val Code = R.drawable.fg_ic_code

    val catalog: List<Pair<String, Int>> by lazy {
        listOf(
            "Home" to Home,
            "Block" to Block,
            "Hourglass" to Hourglass,
            "Settings" to Settings,
            "ArrowBack" to ArrowBack,
            "ArrowForward" to ArrowForward,
            "ChevronRight" to ChevronRight,
            "ChevronDown" to ChevronDown,
            "ChevronUp" to ChevronUp,
            "Close" to Close,
            "Check" to Check,
            "CheckCircle" to CheckCircle,
            "Add" to Add,
            "Remove" to Remove,
            "Delete" to Delete,
            "Edit" to Edit,
            "Search" to Search,
            "Lock" to Lock,
            "LockOpen" to LockOpen,
            "LockClock" to LockClock,
            "Shield" to Shield,
            "Security" to Security,
            "VerifiedUser" to VerifiedUser,
            "Admin" to Admin,
            "Key" to Key,
            "Accessibility" to Accessibility,
            "Account" to Account,
            "People" to People,
            "Supervisor" to Supervisor,
            "Phone" to Phone,
            "Device" to Device,
            "BatteryAlert" to BatteryAlert,
            "BatteryCharging" to BatteryCharging,
            "BatterySaver" to BatterySaver,
            "Notifications" to Notifications,
            "Info" to Info,
            "Warning" to Warning,
            "Privacy" to Privacy,
            "Timer" to Timer,
            "Schedule" to Schedule,
            "PlayCircle" to PlayCircle,
            "SoundWave" to SoundWave,
            "Vibration" to Vibration,
            "Mindful" to Mindful,
            "Heart" to Heart,
            "Image" to Image,
            "Wallpaper" to Wallpaper,
            "Layers" to Layers,
            "Language" to Language,
            "Email" to Email,
            "Launch" to Launch,
            "Exit" to Exit,
            "CloudDone" to CloudDone,
            "Rocket" to Rocket,
            "Touch" to Touch,
            "Visibility" to Visibility,
            "VisibilityOff" to VisibilityOff,
            "Android" to Android,
            "Power" to Power,
            "Notice" to Notice,
            "Help" to Help,
            "Copyright" to Copyright,
            "Code" to Code,
        )
    }
}

@Composable
fun FgIcon(
    @DrawableRes icon: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current
) {
    Icon(
        painter = painterResource(id = icon),
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint
    )
}
