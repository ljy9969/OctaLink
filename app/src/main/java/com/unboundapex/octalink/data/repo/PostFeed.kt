package com.unboundapex.octalink.data.repo

import com.unboundapex.octalink.data.schema.PostDoc

/**
 * 커뮤니티 피드 = 내 체육관 글 + 전체 공지. 두 목록을 합쳐 같은 글은 한 번만, 최신순으로.
 * (공지 우선 정렬 등 화면 정렬은 PostsViewModel 이 한다.)
 */
fun mergePostFeeds(myGym: List<PostDoc>, allGyms: List<PostDoc>): List<PostDoc> =
    (myGym + allGyms)
        .distinctBy { it.id }
        .sortedByDescending { it.createdAt }
