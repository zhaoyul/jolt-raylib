(ns lesson.spectrum-test
  (:require [clojure.test :refer [deftest is testing]]
            [lesson.spectrum :as sut]))

(defn- close?
  [expected actual]
  (< (Math/abs (- (double expected) (double actual))) 1e-6))

(deftest fft-shape-and-size
  (testing "only powers of two >= 2 are accepted"
    (is (false? (sut/power-of-two? 1)))
    (is (true? (sut/power-of-two? 2)))
    (is (true? (sut/power-of-two? 1024)))
    (is (false? (sut/power-of-two? 1000))))
  (testing "an impulse has equal energy in every bin"
    (is (= [0.125 0.125 0.125 0.125]
           (sut/fft-magnitudes [1 0 0 0 0 0 0 0] false))))
  (testing "DC lives entirely in bin 0"
    (is (= [1.0 0.0 0.0 0.0]
           (sut/fft-magnitudes (repeat 8 1.0) false))))
  (testing "a bin-1 sine of amplitude 0.5 has magnitude 0.25"
    (let [samples (mapv (fn [i] (* 0.5 (Math/sin (* 2.0 Math/PI (/ i 8.0)))))
                        (range 8))
          bins (sut/fft-magnitudes samples false)]
      (is (close? 0.25 (nth bins 1)))
      (doseq [i [0 2 3]]
        (is (close? 0.0 (nth bins i))))))
  (testing "the Blackman window tapers the ends"
    (is (close? 0.0 (sut/blackman-weight 0 8)))
    (is (< (sut/blackman-weight 0 8) (sut/blackman-weight 3 8)))
    (is (= 4 (count (sut/fft-magnitudes (repeat 8 0.0) true)))))
  (testing "bad sizes fail loudly with the offending n"
    (let [e (try (sut/fft-magnitudes [1 2 3] false)
                 (catch Throwable t t))]
      (is (instance? clojure.lang.ExceptionInfo e))
      (is (= 3 (:n (ex-data e)))))))

(deftest db-and-smoothing
  (testing "dB maps -100..-30 to 0..1"
    (is (close? 0.0 (sut/normalize-db 1e-5)))
    (is (close? 1.0 (sut/normalize-db (Math/pow 10 -1.5))))
    (is (close? (/ 40.0 70.0) (sut/normalize-db 1e-3))))
  (testing "smoothing is 0.8 old + 0.2 new"
    (let [[first-prev first-bars]
          (sut/smooth-spectrum (repeat 8 0.0) (repeat 8 1.0))
          [second-prev _]
          (sut/smooth-spectrum first-prev (repeat 8 1.0))]
      (is (every? #(close? 0.2 %) first-prev))
      (is (every? #(close? 1.0 %) first-bars))
      (is (every? #(close? 0.36 %) second-prev))))
  (testing "bar vectors must match"
    (let [e (try (sut/smooth-spectrum [0.0 0.0] [1.0])
                 (catch Throwable t t))]
      (is (instance? clojure.lang.ExceptionInfo e))
      (is (= {:previous 2 :magnitudes 1} (ex-data e))))))
