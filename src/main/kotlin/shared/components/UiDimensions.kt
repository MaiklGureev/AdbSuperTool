package ru.gureev.shared.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Single source of truth for desktop layout and control metrics. */
internal object UiDimensions {
    val none = 0.dp
    val borderWidth = 1.dp
    val activeDividerWidth = 3.dp
    val dialogElevation = 6.dp

    val spacing2 = 2.dp
    val spacing3 = 3.dp
    val spacing4 = 4.dp
    val spacing5 = 5.dp
    val spacing6 = 6.dp
    val spacing8 = 8.dp
    val spacing9 = 9.dp
    val spacing10 = 10.dp
    val spacing12 = 12.dp
    val spacing14 = 14.dp
    val spacing16 = 16.dp
    val spacing18 = 18.dp
    val spacing20 = 20.dp
    val spacing22 = 22.dp
    val spacing24 = 24.dp

    val controlHeight = 44.dp
    val compactControlHeight = 36.dp
    val fieldHeight = 56.dp
    val listRowHeight = 52.dp
    val buttonMinWidth = 64.dp
    val buttonHorizontalPadding = 18.dp
    val buttonVerticalPadding = 8.dp
    val filterChipHorizontalPadding = 12.dp
    val filterChipVerticalPadding = 6.dp
    val defaultButtonPadding = PaddingValues(horizontal = buttonHorizontalPadding, vertical = buttonVerticalPadding)
    val refreshButtonHorizontalPadding = 14.dp

    val panelPadding = 16.dp
    val panelContentSpacing = 10.dp
    val statusDotSize = 6.dp
    val choiceMaxWidth = 285.dp
    val compactChoiceMaxWidth = 220.dp
    val choiceContentSpacing = 8.dp
    val inputLineHeight = 20.sp
    val inputVerticalPadding = 8.dp
    val inputLabelTopPadding = 8.dp

    val shapeExtraSmall = 6.dp
    val shapeSmall = 8.dp
    val shapeMedium = 12.dp
    val shapeLarge = 16.dp
    val headlineFontSize = 28.sp
    val headlineLineHeight = 34.sp
    val labelSmallFontSize = 11.sp
    val labelSmallLetterSpacing = 0.6.sp

    val windowDefaultWidth = 1220.dp
    val windowDefaultHeight = 800.dp
    val windowMinimumWidth = 920
    val windowMinimumHeight = 600
    val workbenchCompactBreakpoint = 1100.dp
    val contentCompactHorizontalPadding = 14.dp
    val contentHorizontalPadding = 20.dp
    val contentBottomPadding = 20.dp
    val activityBarMinHeight = 44.dp
    val activityBarHorizontalPadding = 24.dp

    val navigationCompactWidth = 72.dp
    val navigationWidth = 208.dp
    val navigationBrandHeight = 56.dp
    val navigationCompactBrandPadding = 18.dp
    val navigationBrandPadding = 16.dp
    val navigationLogoSize = 34.dp
    val navigationLogoStrokeWidth = 1.8.dp
    val navigationItemHeight = 40.dp
    val iconSize = 16.dp
    val iconStrokeWidth = 1.2.dp
    val buttonIconSpacing = 6.dp
    val navigationSelectionWidth = 2.dp
    val navigationSelectionHeight = 14.dp
    val deviceBarHeight = 52.dp
    val pageTitleTopPadding = 14.dp

    val mirrorMinimumWidth = 280.dp
    val mirrorDefaultWidth = 340.dp
    val mirrorResizeHandleWidth = 12.dp
    val mirrorHeaderHeight = 52.dp

    val outputHeaderHeight = 44.dp
    val outputMinimumHeight = 100.dp
    val outputMaximumHeight = 280.dp

    val appsCompactBreakpoint = 900.dp
    val appsDockWidth = 340.dp
    val appsDialogWidth = 380.dp
    val appIconSize = 40.dp
    val appListIconSize = 36.dp
    val appInspectorIconSize = 44.dp
    val appCopyButtonSize = 36.dp
    val smallIconButtonSize = 32.dp
    val progressIndicatorSize = 18.dp
    val smallProgressIndicatorSize = 16.dp
    val progressIndicatorStrokeWidth = 2.dp

    val logcatAppSelectorWidth = 260.dp
    val logcatFieldWidth = 104.dp
    val logcatHeaderHorizontalPadding = 14.dp
    val logcatHeaderVerticalPadding = 9.dp

    val filesFilterWidth = 240.dp
    val filesNavigationButtonSize = 40.dp
    val filesBreadcrumbHeight = 32.dp
    val filesCheckboxSize = 34.dp
    val filesRowMinimumHeight = 34.dp
    val filesIconColumnWidth = 24.dp
    val filesSizeColumnWidth = 82.dp
    val filesModifiedColumnWidth = 128.dp
    val filesPermissionsColumnWidth = 104.dp

    val processTableMinimumWidth = 900.dp
    val processHeaderHeight = 42.dp
    val processRowHeight = 44.dp
    val processPidColumnWidth = 72.dp
    val processUserColumnWidth = 112.dp
    val processRssColumnWidth = 92.dp
    val processStateColumnWidth = 66.dp
    val processCpuTimeColumnWidth = 100.dp
    val processInspectorWidth = 320.dp
    val processInfoLabelWidth = 92.dp

    val devicePairCodeWidth = 78.dp
    val toolsRowMinimumHeight = 60.dp
}
