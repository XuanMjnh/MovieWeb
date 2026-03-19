package com.streaming.movieplatform.service.impl;

import com.streaming.movieplatform.entity.SubscriptionPlan;
import com.streaming.movieplatform.entity.User;
import com.streaming.movieplatform.entity.UserSubscription;
import com.streaming.movieplatform.entity.Wallet;
import com.streaming.movieplatform.entity.WalletTransaction;
import com.streaming.movieplatform.enums.SubscriptionStatus;
import com.streaming.movieplatform.enums.TransactionStatus;
import com.streaming.movieplatform.enums.TransactionType;
import com.streaming.movieplatform.exception.BusinessException;
import com.streaming.movieplatform.exception.ResourceNotFoundException;
import com.streaming.movieplatform.repository.SubscriptionPlanRepository;
import com.streaming.movieplatform.repository.UserSubscriptionRepository;
import com.streaming.movieplatform.repository.WalletRepository;
import com.streaming.movieplatform.repository.WalletTransactionRepository;
import com.streaming.movieplatform.service.SubscriptionService;
import com.streaming.movieplatform.util.ReferenceCodeUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@Transactional
public class SubscriptionServiceImpl implements SubscriptionService {

    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final UserSubscriptionRepository userSubscriptionRepository;
    private final WalletRepository walletRepository;
    private final WalletTransactionRepository walletTransactionRepository;

    public SubscriptionServiceImpl(SubscriptionPlanRepository subscriptionPlanRepository,
                                   UserSubscriptionRepository userSubscriptionRepository,
                                   WalletRepository walletRepository,
                                   WalletTransactionRepository walletTransactionRepository) {
        this.subscriptionPlanRepository = subscriptionPlanRepository;
        this.userSubscriptionRepository = userSubscriptionRepository;
        this.walletRepository = walletRepository;
        this.walletTransactionRepository = walletTransactionRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubscriptionPlan> getActivePlans() {
        return subscriptionPlanRepository.findByActiveTrueOrderByPriceAsc();
    }

    @Override
    public UserSubscription purchasePlan(User user, Long planId) {
        SubscriptionPlan plan = subscriptionPlanRepository.findById(planId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy gói thành viên"));
        if (!plan.isActive()) {
            throw new BusinessException("Gói thành viên đã bị vô hiệu hóa");
        }

        Wallet wallet = walletRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ví tiền"));

        refreshStatus(user);
        UserSubscription current = getCurrentSubscription(user);

        if (wallet.getBalance().compareTo(plan.getPrice()) < 0) {
            throw new BusinessException("Số dư ví không đủ để mua gói thành viên này");
        }

        wallet.setBalance(wallet.getBalance().subtract(plan.getPrice()));
        walletRepository.save(wallet);

        WalletTransaction walletTransaction = new WalletTransaction();
        walletTransaction.setWallet(wallet);
        walletTransaction.setUser(user);
        walletTransaction.setType(TransactionType.SUBSCRIPTION_PURCHASE);
        walletTransaction.setStatus(TransactionStatus.SUCCESS);
        walletTransaction.setAmount(plan.getPrice());
        walletTransaction.setBalanceAfter(wallet.getBalance());
        walletTransaction.setReferenceCode(ReferenceCodeUtil.generate("SUB"));
        walletTransaction.setDescription("Thanh toán gói " + plan.getName());
        walletTransactionRepository.save(walletTransaction);

        if (current != null && current.getPlan().getId().equals(plan.getId())) {
            current.setEndDate(current.getEndDate().plusDays(plan.getDurationDays()));
            current.setPaidAmount(current.getPaidAmount().add(plan.getPrice()));
            return userSubscriptionRepository.save(current);
        }

        if (current != null) {
            current.setStatus(SubscriptionStatus.EXPIRED);
            userSubscriptionRepository.save(current);
        }

        UserSubscription newSubscription = new UserSubscription();
        newSubscription.setUser(user);
        newSubscription.setPlan(plan);
        newSubscription.setStartDate(LocalDate.now());
        newSubscription.setEndDate(LocalDate.now().plusDays(plan.getDurationDays()));
        newSubscription.setStatus(SubscriptionStatus.ACTIVE);
        newSubscription.setPaidAmount(plan.getPrice());
        return userSubscriptionRepository.save(newSubscription);
    }

    @Override
    @Transactional(readOnly = true)
    public UserSubscription getCurrentSubscription(User user) {
        UserSubscription subscription = userSubscriptionRepository
                .findFirstByUserIdAndStatusOrderByEndDateDesc(user.getId(), SubscriptionStatus.ACTIVE)
                .orElse(null);
        if (subscription == null) {
            return null;
        }
        if (subscription.getEndDate().isBefore(LocalDate.now())) {
            return null;
        }
        return subscription;
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserSubscription> getSubscriptionHistory(User user) {
        return userSubscriptionRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserSubscription> getLatestSubscriptions() {
        return userSubscriptionRepository.findTop20ByOrderByCreatedAtDesc();
    }

    @Override
    public void refreshStatus(User user) {
        UserSubscription subscription = userSubscriptionRepository
                .findFirstByUserIdAndStatusOrderByEndDateDesc(user.getId(), SubscriptionStatus.ACTIVE)
                .orElse(null);
        if (subscription != null && subscription.getEndDate().isBefore(LocalDate.now())) {
            subscription.setStatus(SubscriptionStatus.EXPIRED);
            userSubscriptionRepository.save(subscription);
        }
    }
}
