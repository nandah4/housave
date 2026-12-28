package neyustira.housave.feature.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.coroutines.launch
import neyustira.housave.R
import neyustira.housave.core.designsystem.component.HousavePrimaryButton
import neyustira.housave.core.designsystem.theme.HousaveDimens
import neyustira.housave.core.designsystem.theme.HousaveRadius
import neyustira.housave.core.designsystem.theme.HousaveTheme

private const val ONBOARDING_PAGE_COUNT = 2

@Composable
fun OnboardingScreen(
    onContinueToRooms: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(pageCount = { ONBOARDING_PAGE_COUNT })
    val coroutineScope = rememberCoroutineScope()

    val isLastPage = pagerState.currentPage == ONBOARDING_PAGE_COUNT - 1
    val pageIndicatorLabel = stringResource(
        R.string.cd_onboarding_page_indicator,
        pagerState.currentPage + 1,
        ONBOARDING_PAGE_COUNT
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = HousaveDimens.ScreenHorizontalPadding)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = HousaveDimens.TopBarHeight),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isLastPage) {
                TextButton(
                    onClick = onContinueToRooms,
                    modifier = Modifier.heightIn(min = HousaveDimens.MinTouchTarget)
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_skip),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { page ->
            when (page) {
                0 -> OnboardingHeroSlide()
                else -> OnboardingFeaturesSlide()
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = HousaveDimens.Space20)
                .semantics { contentDescription = pageIndicatorLabel },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(ONBOARDING_PAGE_COUNT) { index ->
                val selected = index == pagerState.currentPage
                Box(
                    modifier = Modifier
                        .padding(horizontal = HousaveDimens.Space4)
                        .height(HousaveDimens.PagerDotSize)
                        .width(
                            if (selected) HousaveDimens.PagerDotActiveWidth else HousaveDimens.PagerDotSize
                        )
                        .clip(CircleShape)
                        .background(
                            if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline
                            }
                        )
                )
            }
        }

        HousavePrimaryButton(
            text = stringResource(
                if (isLastPage) R.string.onboarding_choose_rooms else R.string.onboarding_continue
            ),
            onClick = {
                if (isLastPage) {
                    onContinueToRooms()
                } else {
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(HousaveDimens.Space20))
    }
}

@Composable
private fun OnboardingHeroSlide(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = HousaveDimens.Space8),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(HousaveDimens.OnboardingLogoSize + HousaveDimens.Space24),
            shape = RoundedCornerShape(HousaveRadius.Card),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(HousaveDimens.BorderWidth, MaterialTheme.colorScheme.outline)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Image(
                    painter = painterResource(id = R.drawable.ic_splash_logo),
                    contentDescription = stringResource(R.string.cd_onboarding_logo),
                    modifier = Modifier.size(HousaveDimens.OnboardingLogoSize)
                )
            }
        }

        Spacer(modifier = Modifier.height(HousaveDimens.Space32))

        Text(
            text = stringResource(R.string.onboarding_slide1_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(HousaveDimens.Space12))

        Text(
            text = stringResource(R.string.onboarding_slide1_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun OnboardingFeaturesSlide(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = HousaveDimens.Space4),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.onboarding_slide2_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Start
        )

        Spacer(modifier = Modifier.height(HousaveDimens.Space10))

        Text(
            text = stringResource(R.string.onboarding_slide2_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Start
        )

        Spacer(modifier = Modifier.height(HousaveDimens.Space24))

        Column(verticalArrangement = Arrangement.spacedBy(HousaveDimens.CardGap)) {
            OnboardingFeatureRow(
                icon = Icons.Outlined.AccountTree,
                title = stringResource(R.string.onboarding_feature_hierarchy_title),
                description = stringResource(R.string.onboarding_feature_hierarchy_desc)
            )
            OnboardingFeatureRow(
                icon = Icons.Outlined.WifiOff,
                title = stringResource(R.string.onboarding_feature_offline_title),
                description = stringResource(R.string.onboarding_feature_offline_desc)
            )
            OnboardingFeatureRow(
                icon = Icons.Outlined.Archive,
                title = stringResource(R.string.onboarding_feature_backup_title),
                description = stringResource(R.string.onboarding_feature_backup_desc)
            )
        }
    }
}

@Composable
private fun OnboardingFeatureRow(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(HousaveRadius.Card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(HousaveDimens.BorderWidth, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(HousaveDimens.CardPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(HousaveDimens.OnboardingFeatureIconBoxSize)
                    .clip(RoundedCornerShape(HousaveRadius.Thumbnail))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(HousaveDimens.Space24)
                )
            }

            Spacer(modifier = Modifier.width(HousaveDimens.Space14))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(HousaveDimens.Space2))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingScreenPreview() {
    HousaveTheme {
        OnboardingScreen(onContinueToRooms = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingFeaturesSlidePreview() {
    HousaveTheme {
        Box(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(HousaveDimens.ScreenHorizontalPadding)
        ) {
            OnboardingFeaturesSlide()
        }
    }
}
