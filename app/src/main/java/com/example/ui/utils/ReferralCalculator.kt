package com.example.ui.utils

import com.example.data.db.MemberEntity

object ReferralCalculator {

    fun isSponsorMatch(candidateSponsor: String?, target: MemberEntity): Boolean {
        if (candidateSponsor.isNullOrBlank()) return false
        val s = candidateSponsor.trim()
        val tId = target.memberId.trim()
        val sClean = s.removePrefix("QI").removePrefix("qi").trim()
        val tClean = tId.removePrefix("QI").removePrefix("qi").trim()

        if (s.equals(tId, ignoreCase = true)) return true
        if (sClean.isNotEmpty() && tClean.isNotEmpty() && sClean.equals(tClean, ignoreCase = true)) return true
        if (s.equals(target.mobile.trim(), ignoreCase = true)) return true
        if (s.equals(target.name.trim(), ignoreCase = true)) return true

        return false
    }

    data class MemberHierarchy(
        val level1: List<MemberEntity>,
        val level2: List<MemberEntity>,
        val level3: List<MemberEntity>,
        val totalMembersCount: Int,
        val earnedCommission: Int,
        val paidCommission: Int,
        val pendingCommission: Int
    )

    fun calculateHierarchy(
        target: MemberEntity,
        allMembers: List<MemberEntity>
    ): MemberHierarchy {
        val nonAdminMembers = allMembers.filter { !it.isAdmin && it.memberId != target.memberId }

        // Level 1: Direct referrals
        val l1 = nonAdminMembers.filter { isSponsorMatch(it.sponsorId, target) }
        val l1Ids = l1.map { it.memberId }.toSet()

        // Level 2: 2nd level
        val l2 = nonAdminMembers.filter { member ->
            member.memberId !in l1Ids &&
            l1.any { isSponsorMatch(member.sponsorId, it) }
        }
        val l2Ids = l2.map { it.memberId }.toSet()

        // Level 3: 3rd level
        val l3 = nonAdminMembers.filter { member ->
            member.memberId !in l1Ids &&
            member.memberId !in l2Ids &&
            l2.any { isSponsorMatch(member.sponsorId, it) }
        }

        val l1Comm = l1.size * 50
        val l2Comm = l2.size * 30
        val l3Comm = l3.size * 20
        val totalEarned = l1Comm + l2Comm + l3Comm
        val paid = target.paidCommission.toInt()
        val pending = maxOf(0, totalEarned - paid)

        return MemberHierarchy(
            level1 = l1,
            level2 = l2,
            level3 = l3,
            totalMembersCount = l1.size + l2.size + l3.size,
            earnedCommission = totalEarned,
            paidCommission = paid,
            pendingCommission = pending
        )
    }

    fun calculateEarnedCommission(target: MemberEntity, allMembers: List<MemberEntity>): Int {
        return calculateHierarchy(target, allMembers).earnedCommission
    }
}
