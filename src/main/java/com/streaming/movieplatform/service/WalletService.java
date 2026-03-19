package com.streaming.movieplatform.service;

import com.streaming.movieplatform.dto.DepositRequest;
import com.streaming.movieplatform.entity.PaymentTransaction;
import com.streaming.movieplatform.entity.User;
import com.streaming.movieplatform.entity.Wallet;
import com.streaming.movieplatform.entity.WalletTransaction;

import java.util.List;

public interface WalletService {
    Wallet getWallet(User user);
    WalletTransaction deposit(User user, DepositRequest request);
    List<WalletTransaction> getTransactions(User user);
    List<WalletTransaction> getLatestTransactions();
    List<PaymentTransaction> getPaymentTransactions();
}
