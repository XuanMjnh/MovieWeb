package com.streaming.movieplatform.service.impl;

import com.streaming.movieplatform.dto.DepositRequest;
import com.streaming.movieplatform.entity.PaymentTransaction;
import com.streaming.movieplatform.entity.User;
import com.streaming.movieplatform.entity.Wallet;
import com.streaming.movieplatform.entity.WalletTransaction;
import com.streaming.movieplatform.enums.TransactionStatus;
import com.streaming.movieplatform.enums.TransactionType;
import com.streaming.movieplatform.exception.BusinessException;
import com.streaming.movieplatform.exception.ResourceNotFoundException;
import com.streaming.movieplatform.repository.PaymentTransactionRepository;
import com.streaming.movieplatform.repository.WalletRepository;
import com.streaming.movieplatform.repository.WalletTransactionRepository;
import com.streaming.movieplatform.service.WalletService;
import com.streaming.movieplatform.util.ReferenceCodeUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@Transactional
public class WalletServiceImpl implements WalletService {

    private final WalletRepository walletRepository;
    private final WalletTransactionRepository walletTransactionRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;

    @Value("${app.deposit-payment-provider}")
    private String paymentProvider;

    public WalletServiceImpl(WalletRepository walletRepository,
                             WalletTransactionRepository walletTransactionRepository,
                             PaymentTransactionRepository paymentTransactionRepository) {
        this.walletRepository = walletRepository;
        this.walletTransactionRepository = walletTransactionRepository;
        this.paymentTransactionRepository = paymentTransactionRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Wallet getWallet(User user) {
        if (user == null) {
            throw new BusinessException("Bạn cần đăng nhập để sử dụng ví tiền");
        }
        return walletRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy ví của người dùng"));
    }

    @Override
    public WalletTransaction deposit(User user, DepositRequest request) {
        Wallet wallet = getWallet(user);
        BigDecimal newBalance = wallet.getBalance().add(request.getAmount());
        wallet.setBalance(newBalance);
        walletRepository.save(wallet);

        String reference = ReferenceCodeUtil.generate("DEP");

        WalletTransaction walletTransaction = new WalletTransaction();
        walletTransaction.setWallet(wallet);
        walletTransaction.setUser(user);
        walletTransaction.setType(TransactionType.DEPOSIT);
        walletTransaction.setStatus(TransactionStatus.SUCCESS);
        walletTransaction.setAmount(request.getAmount());
        walletTransaction.setBalanceAfter(newBalance);
        walletTransaction.setReferenceCode(reference);
        walletTransaction.setDescription("Nạp tiền mô phỏng vào ví thành công");
        walletTransactionRepository.save(walletTransaction);

        PaymentTransaction paymentTransaction = new PaymentTransaction();
        paymentTransaction.setUser(user);
        paymentTransaction.setWalletTransaction(walletTransaction);
        paymentTransaction.setAmount(request.getAmount());
        paymentTransaction.setProvider(paymentProvider);
        paymentTransaction.setExternalReference(reference);
        paymentTransaction.setStatus(TransactionStatus.SUCCESS);
        paymentTransactionRepository.save(paymentTransaction);

        return walletTransaction;
    }

    @Override
    @Transactional(readOnly = true)
    public List<WalletTransaction> getTransactions(User user) {
        return walletTransactionRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public List<WalletTransaction> getLatestTransactions() {
        return walletTransactionRepository.findTop10ByOrderByCreatedAtDesc();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentTransaction> getPaymentTransactions() {
        return paymentTransactionRepository.findAllByOrderByCreatedAtDesc();
    }
}
